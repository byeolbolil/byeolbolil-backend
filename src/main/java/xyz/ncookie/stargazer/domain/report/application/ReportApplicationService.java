package xyz.ncookie.stargazer.domain.report.application;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

import org.springframework.data.domain.Slice;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import lombok.extern.slf4j.Slf4j;
import xyz.ncookie.stargazer.domain.geocode.domain.GeocodeDomainService;
import xyz.ncookie.stargazer.domain.media.domain.MediaDomainService;
import xyz.ncookie.stargazer.domain.media.dto.response.MediaResponse;
import xyz.ncookie.stargazer.domain.media.entity.ReportMedia;
import xyz.ncookie.stargazer.domain.member.domain.MemberDomainService;
import xyz.ncookie.stargazer.domain.member.entity.Member;
import xyz.ncookie.stargazer.domain.report.application.dto.FindNearbyReportsCommand;
import xyz.ncookie.stargazer.domain.report.application.dto.PhotoSummaryCommand;
import xyz.ncookie.stargazer.domain.report.application.dto.SavePlaceReportCommand;
import xyz.ncookie.stargazer.domain.member.exception.MemberErrorCode;
import xyz.ncookie.stargazer.domain.member.exception.MemberException;
import xyz.ncookie.stargazer.domain.report.application.dto.SaveReportCommand;
import xyz.ncookie.stargazer.domain.report.application.dto.UpdateReportCommand;
import xyz.ncookie.stargazer.domain.report.domain.AdjacentSpots;
import xyz.ncookie.stargazer.domain.report.domain.ReportDomainService;
import xyz.ncookie.stargazer.domain.report.domain.ReportDomainService.ReportPage;
import xyz.ncookie.stargazer.domain.report.dto.response.NearbyReportsResponse;
import xyz.ncookie.stargazer.domain.report.dto.response.PhotoSummaryResponse;
import xyz.ncookie.stargazer.domain.report.dto.response.PlacedReportResponse;
import xyz.ncookie.stargazer.domain.report.dto.response.RecentReportsResponse;
import xyz.ncookie.stargazer.domain.report.dto.response.ReportMapResponse;
import xyz.ncookie.stargazer.domain.report.dto.response.MemberProfileResponse;
import xyz.ncookie.stargazer.domain.report.dto.response.ReportResponse;
import xyz.ncookie.stargazer.domain.report.dto.response.SpotReportsResponse;
import xyz.ncookie.stargazer.domain.report.entity.MoonStage;
import xyz.ncookie.stargazer.domain.report.entity.ObservationReport;
import xyz.ncookie.stargazer.domain.report.entity.ReportLocation;
import xyz.ncookie.stargazer.domain.report.entity.ReportOutcome;
import xyz.ncookie.stargazer.domain.report.exception.ReportErrorCode;
import xyz.ncookie.stargazer.domain.report.exception.ReportException;
import xyz.ncookie.stargazer.domain.skylight.domain.SkyLightDomainService;
import xyz.ncookie.stargazer.domain.spot.domain.ObservationSpotDomainService;
import xyz.ncookie.stargazer.domain.spot.domain.ReportablePlace;
import xyz.ncookie.stargazer.domain.spot.entity.ObservationSpot;

/**
 * 다녀온 사람이 남기는 관측 후기. 명소나 좌표 하나에 붙고, 고르는 것에 더해 사진을 붙이면 글을 함께 적는다
 * (docs/decisions.md 2026-11-27 "관측 후기: 글 없이 고르는 것만 받는다", 2026-11-29 "사진과 영상 후기",
 * 2026-11-29 "근처 후기와 좌표 후기").
 * 남에게 보내는 응답에는 위치를 공개하지 않은 좌표 후기의 좌표를 싣지 않는다.
 * 명소 바로 옆(300m 안)에 남긴, 위치를 공개한 좌표 후기는 명소의 후기 수와 목록, 사진, 지도에서 그 명소의 후기로 센다
 * (AdjacentSpots, docs/decisions.md 2026-12-03 "명소 바로 옆의 좌표 후기"). 저장된 후기는 그대로이고 응답의 spotId도 null이다.
 */
@Slf4j
@Service
public class ReportApplicationService {

	private final ReportDomainService reportDomainService;
	private final ObservationSpotDomainService observationSpotDomainService;
	private final MemberDomainService memberDomainService;
	private final MediaDomainService mediaDomainService;
	private final GeocodeDomainService geocodeDomainService;
	private final SkyLightDomainService skyLightDomainService;
	private final TransactionTemplate transactionTemplate;

	public ReportApplicationService(
		ReportDomainService reportDomainService,
		ObservationSpotDomainService observationSpotDomainService,
		MemberDomainService memberDomainService,
		MediaDomainService mediaDomainService,
		GeocodeDomainService geocodeDomainService,
		SkyLightDomainService skyLightDomainService,
		PlatformTransactionManager transactionManager
	) {
		this.reportDomainService = reportDomainService;
		this.observationSpotDomainService = observationSpotDomainService;
		this.memberDomainService = memberDomainService;
		this.mediaDomainService = mediaDomainService;
		this.geocodeDomainService = geocodeDomainService;
		this.skyLightDomainService = skyLightDomainService;
		this.transactionTemplate = new TransactionTemplate(transactionManager);
	}

	/**
	 * 같은 밤의 후기를 남기거나 고쳐 쓴다. 같은 요청이 동시에 오면(앱의 재시도, 두 기기) 둘 다 빈 것을 보고 넣으려다
	 * 하나가 유니크 키에 걸린다. 그 트랜잭션은 되돌릴 수밖에 없으니 새 트랜잭션에서 한 번 더 해서, 먼저 들어간 줄을
	 * 고쳐 쓴다. 그래서 PUT이 동시에 와도 멱등이다.
	 */
	public ReportResponse save(SaveReportCommand command) {
		try {
			return transactionTemplate.execute(status -> saveOnce(command));
		} catch (DataIntegrityViolationException duplicate) {
			return transactionTemplate.execute(status -> saveOnce(command));
		}
	}

	private ReportResponse saveOnce(SaveReportCommand command) {
		ObservationSpot spot = observationSpotDomainService.findById(command.spotId());
		reportDomainService.validateReportable(spot);
		reportDomainService.validateNight(command.nightDate());
		Member member = memberDomainService.findById(command.memberId());

		ObservationReport report = reportDomainService.save(
			member, spot, command.nightDate(), command.outcome(), command.conditions(), command.text());
		return toMine(report, mediaDomainService.findReadyByReport(List.of(report.getId())),
			reportDomainService.moonStages(List.of(member.getId())));
	}

	/** 후기와 붙은 사진을 함께 지운다 */
	@Transactional
	public void delete(Long memberId, Long spotId, LocalDate nightDate) {
		observationSpotDomainService.findById(spotId);
		ObservationReport report = reportDomainService.findOwn(memberId, spotId, nightDate);
		mediaDomainService.deleteAllOfReport(report.getId());
		reportDomainService.delete(report);
	}

	/** 로그인하지 않았으면 memberId가 null이고 내 후기가 비어 있다 */
	@Transactional(readOnly = true)
	public SpotReportsResponse getReports(Long spotId, Long memberId) {
		ObservationSpot spot = observationSpotDomainService.findById(spotId);
		reportDomainService.validateReportable(spot);

		Set<Long> adjacent = adjacentReportIds(spotId);
		Map<ReportOutcome, Long> counts = reportDomainService.countByOutcome(spotId, adjacent);
		List<ObservationReport> recentReports = reportDomainService.findRecent(spotId, adjacent);
		List<ObservationReport> mineReports = (memberId == null) ? List.of()
			: reportDomainService.findMine(memberId, spotId);

		List<ObservationReport> all = Stream.concat(recentReports.stream(), mineReports.stream()).toList();
		Map<Long, List<ReportMedia>> media = mediaOf(all.stream());
		Map<Long, MoonStage> moons = moonsOf(all);

		List<ReportResponse> recent = recentReports.stream().map(report -> toPublic(report, media, moons)).toList();
		List<ReportResponse> mine = mineReports.stream().map(report -> toMine(report, media, moons)).toList();

		long total = counts.values().stream().mapToLong(Long::longValue).sum();
		return new SpotReportsResponse(spotId, total, counts, recent, mine);
	}

	/**
	 * 좌표에 후기를 남긴다. 지역 이름은 트랜잭션 밖에서 먼저 찾고, 찾지 못해도 후기는 저장한다.
	 * 같은 밤 1km 안의 내 좌표 후기는 고쳐 쓰므로, 같은 회원의 요청이 동시에 와도 둘 다 새로 넣지 않게 회원 줄을 잠근다.
	 * 하루 상한은 지명 서버를 부르기 전에 한 번 보고, 잠근 뒤에 다시 센다.
	 */
	public PlacedReportResponse saveAt(SavePlaceReportCommand command) {
		skyLightDomainService.requireSupported(command.latitude(), command.longitude());
		reportDomainService.validateNight(command.nightDate());
		reportDomainService.validateDailyLimit(command.memberId(), command.latitude(), command.longitude(),
			command.nightDate());
		String areaName = findAreaName(command.latitude(), command.longitude());
		return transactionTemplate.execute(status -> {
			Member member = memberDomainService.findByIdForUpdate(command.memberId());
			ObservationReport report = reportDomainService.saveAt(member, command.latitude(), command.longitude(),
				command.locationPublic(), areaName, command.nightDate(), command.outcome(), command.conditions(),
				command.text());
			return toPlaced(report, mediaOf(Stream.of(report)), moonsOf(List.of(report)), command.memberId(), null);
		});
	}

	/**
	 * 내 후기를 고친다. 자리를 옮기면 새 자리의 지역 이름을 찾고, 옮기지 않아도 지역 이름이 비어 있으면 다시 찾아 본다.
	 * 명소 후기는 고른 것과 글만 고친다.
	 */
	public PlacedReportResponse update(UpdateReportCommand command) {
		ObservationReport current = reportDomainService.findOwnById(command.memberId(), command.reportId());
		if (command.touchesLocation()) {
			reportDomainService.validateMovable(current);
		}
		if (command.moves()) {
			skyLightDomainService.requireSupported(command.latitude(), command.longitude());
		}
		String areaName = null;
		if (command.moves()) {
			areaName = findAreaName(command.latitude(), command.longitude());
		} else if (!current.isSpotReport() && current.getAreaName() == null) {
			areaName = findAreaName(current.getLatitude(), current.getLongitude());
		}

		String foundArea = areaName;
		return transactionTemplate.execute(status -> {
			ObservationReport report = reportDomainService.findOwnById(command.memberId(), command.reportId());
			if (command.moves()) {
				report.moveTo(command.latitude(), command.longitude(), foundArea);
			} else if (foundArea != null && !report.isSpotReport() && report.getAreaName() == null) {
				report.fillAreaName(foundArea);
			}
			if (command.locationPublic() != null) {
				report.changeLocationPublic(command.locationPublic());
			}
			reportDomainService.rewrite(report, command.outcome(), command.conditions(), command.text());
			return toPlaced(report, mediaOf(Stream.of(report)), moonsOf(List.of(report)), command.memberId(), null);
		});
	}

	/** 내 후기와 붙은 사진을 함께 지운다. 명소 후기도 된다 */
	@Transactional
	public void delete(Long memberId, Long reportId) {
		ObservationReport report = reportDomainService.findOwnById(memberId, reportId);
		mediaDomainService.deleteAllOfReport(report.getId());
		reportDomainService.delete(report);
	}

	/** 후기 하나. 내 후기면 정확한 자리와 글이 다 온다. 연결 해제된 회원의 후기는 없는 후기처럼 404다 */
	@Transactional(readOnly = true)
	public PlacedReportResponse getOne(Long reportId, Long memberId) {
		ObservationReport report = reportDomainService.findShownById(reportId);
		return toPlaced(report, mediaOf(Stream.of(report)), moonsOf(List.of(report)), memberId, null);
	}

	/**
	 * 한 자리 근처의 후기. 명소를 중심으로 물으면 그 명소의 후기(here)와 반경 안의 다른 후기(nearby)를 나눈다.
	 * 다른 자리의 현장 사정이 이 명소의 이야기로 읽히지 않게 하려는 것이다.
	 */
	@Transactional(readOnly = true)
	public NearbyReportsResponse getNearby(FindNearbyReportsCommand command) {
		Long memberId = command.memberId();
		int radiusKm = command.radiusKm();
		int page = command.page();

		double latitude;
		double longitude;
		List<ObservationReport> hereReports = List.of();
		Set<Long> adjacent = Set.of();
		if (command.spotId() != null) {
			ObservationSpot spot = observationSpotDomainService.findById(command.spotId());
			latitude = spot.getLatitude();
			longitude = spot.getLongitude();
			adjacent = adjacentReportIds(spot.getId());
			hereReports = reportDomainService.findRecent(spot.getId(), adjacent);
		} else if (command.latitude() != null && command.longitude() != null) {
			latitude = command.latitude();
			longitude = command.longitude();
		} else {
			throw new ReportException(ReportErrorCode.NEARBY_CENTER_REQUIRED);
		}

		ReportPage nearby = reportDomainService.findNearby(latitude, longitude, radiusKm, command.spotId(), adjacent,
			page);
		List<ObservationReport> all = Stream.concat(hereReports.stream(), nearby.reports().stream()).toList();
		Map<Long, List<ReportMedia>> media = mediaOf(all.stream());
		Map<Long, MoonStage> moons = moonsOf(all);
		double[] center = {latitude, longitude};
		return new NearbyReportsResponse(latitude, longitude, radiusKm, command.spotId(),
			hereReports.stream().map(report -> toPlaced(report, media, moons, memberId, null)).toList(),
			nearby.reports().stream().map(report -> toPlaced(report, media, moons, memberId, center)).toList(),
			page, nearby.hasNext());
	}

	/** 전국의 후기. 최근에 올라온 것부터 */
	@Transactional(readOnly = true)
	public RecentReportsResponse getRecent(int page, Long memberId) {
		ReportPage recent = reportDomainService.findRecentPage(page);
		Map<Long, List<ReportMedia>> media = mediaOf(recent.reports().stream());
		Map<Long, MoonStage> moons = moonsOf(recent.reports());
		return new RecentReportsResponse(page, recent.hasNext(),
			recent.reports().stream().map(report -> toPlaced(report, media, moons, memberId, null)).toList());
	}

	@Transactional(readOnly = true)
	public ReportMapResponse getMap() {
		return ReportMapResponse.from(reportDomainService.countForMap(adjacentSpots()));
	}

	/**
	 * 후기를 받는 명소들의 자리. 명소의 자리는 명소 도메인에서 읽어 후기 도메인에 넘긴다.
	 * 요청마다 가벼운 쿼리 둘(명소 좌표, 서는 자리 좌표)이다.
	 */
	private AdjacentSpots adjacentSpots() {
		List<AdjacentSpots.Spot> spots = new ArrayList<>();
		for (ReportablePlace place : observationSpotDomainService.findReportablePlaces()) {
			spots.add(new AdjacentSpots.Spot(place.spotId(), place.title(), place.latitude(), place.longitude(),
				place.points().stream().map(p -> new double[] {p.latitude(), p.longitude()}).toList()));
		}
		return AdjacentSpots.of(spots);
	}

	/** 이 명소에 셈하는 좌표 후기의 id */
	private Set<Long> adjacentReportIds(Long spotId) {
		return new LinkedHashSet<>(reportDomainService.findAdjacent(adjacentSpots(), Set.of(spotId)).keySet());
	}

	/** 행정구역 이름을 찾는다. 지명 서버가 답하지 않거나 바쁘면 비워 두고 후기는 그대로 저장한다 */
	private String findAreaName(double latitude, double longitude) {
		try {
			return geocodeDomainService.findRegionName(latitude, longitude).orElse(null);
		} catch (RuntimeException e) {
			log.warn("후기의 지역 이름을 찾지 못했습니다: {}", e.getMessage());
			return null;
		}
	}

	private Map<Long, List<ReportMedia>> mediaOf(Stream<ObservationReport> reports) {
		return mediaDomainService.findReadyByReport(reports.map(ObservationReport::getId).distinct().toList());
	}

	/**
	 * 자리가 함께 있는 후기. 남의 후기는 위치를 공개했거나 명소 후기일 때만 좌표를 싣는다.
	 * 붙은 사진이 신고로 가려진 좌표 후기는 공개했어도 싣지 않는다(ObservationReport.isLocationShown).
	 * 거리는 남에게 보이는 자리에서 재고 1km 단위로 올린다. center가 null이면 거리를 싣지 않는다.
	 * 작성자의 달은 목록 하나에 대해 moonsOf로 한 번에 구해 넘긴다.
	 */
	private PlacedReportResponse toPlaced(ObservationReport report, Map<Long, List<ReportMedia>> media,
		Map<Long, MoonStage> moons, Long viewerId, double[] center) {
		boolean mine = viewerId != null && report.getMember().getId().equals(viewerId);
		Content content = mine ? mineContent(report, media) : publicContent(report, media);
		boolean showCoordinates = mine || report.isLocationShown();
		Integer distanceKm = (center == null) ? null : ReportLocation.approxKm(ReportLocation.distanceKm(
			center[0], center[1], report.getShownLatitude(), report.getShownLongitude()));
		ObservationSpot spot = report.getSpot();
		return new PlacedReportResponse(
			report.getId(),
			report.getNightDate().toString(),
			report.getCreatedAt().toString(),
			report.getMember().getId(),
			report.getMember().getNickname(),
			moons.get(report.getMember().getId()),
			report.getOutcome(),
			List.copyOf(report.getConditions()),
			content.text(),
			content.media(),
			spot != null ? spot.getId() : null,
			spot != null ? spot.getTitle() : null,
			report.getAreaName(),
			report.isLocationShown(),
			showCoordinates ? report.getLatitude() : null,
			showCoordinates ? report.getLongitude() : null,
			distanceKm,
			mine);
	}

	/**
	 * 회원의 공개 프로필과 그 사람의 후기 한 쪽. 후기는 남에게 보이는 모습 그대로다. 탈퇴했거나 없는 회원,
	 * 후기를 한 번도 남기지 않은 회원은 404다(후기 작성자로 이미 공개된 사람만 프로필이 있다).
	 * 제공자에서 연결을 끊은 회원(연결 해제됨)도 다시 로그인할 때까지 404다.
	 */
	@Transactional(readOnly = true)
	public MemberProfileResponse getProfile(Long memberId, int page, int size) {
		Member member = memberDomainService.findById(memberId);
		if (member.isUnlinked()) {
			throw new MemberException(MemberErrorCode.MEMBER_NOT_FOUND);
		}
		long nights = reportDomainService.countNights(List.of(memberId)).get(memberId);
		if (nights == 0) {
			throw new MemberException(MemberErrorCode.MEMBER_NOT_FOUND);
		}
		Slice<ObservationReport> slice = reportDomainService.findPageOfMember(memberId, page, size);
		MoonStage moon = MoonStage.of(nights);
		Map<Long, MoonStage> moons = Map.of(memberId, moon);
		Map<Long, List<ReportMedia>> media = mediaDomainService.findReadyByReport(
			slice.getContent().stream().map(ObservationReport::getId).toList());
		List<ReportResponse> reports = slice.getContent().stream().map(report -> toPublic(report, media, moons)).toList();

		return new MemberProfileResponse(member.getId(), member.getNickname(), moon, nights,
			mediaDomainService.countVisiblePhotos(memberId),
			slice.getNumber(), slice.getSize(), slice.hasNext(), reports);
	}

	/** 한 명소의 사진 미리보기에 싣는 수. 목록 줄에 작게 붙이는 용도라 다섯이면 넉넉하다 */
	static final int PHOTO_SUMMARY_LATEST = 5;

	/**
	 * 명소 여럿의 최근 사진과 수. 명소 후기와 그 명소에 셈하는 좌표 후기에 붙은, 남에게 보이는 사진만이다
	 * (publicContent와 같은 기준). 명소 수와 상관없이 쿼리 일곱(명소 사진 셋, 명소 자리 둘, 바로 옆 후기와 그 사진 하나씩)으로 끝난다.
	 * 없는 명소와 사진이 없는 명소는 빠진다.
	 */
	@Transactional(readOnly = true)
	public PhotoSummaryResponse getPhotoSummary(PhotoSummaryCommand command) {
		Map<Long, Long> counts = new HashMap<>(mediaDomainService.countVisiblePhotosBySpot(command.spotIds()));
		Map<Long, List<ReportMedia>> latest = new HashMap<>(mediaDomainService.findLatestVisiblePhotosBySpot(
			command.spotIds(), PHOTO_SUMMARY_LATEST));
		addAdjacentPhotos(command.spotIds(), counts, latest);
		List<PhotoSummaryResponse.SpotPhotos> spots = command.spotIds().stream()
			.filter(spotId -> counts.containsKey(spotId) && latest.containsKey(spotId))
			.map(spotId -> new PhotoSummaryResponse.SpotPhotos(spotId, counts.get(spotId),
				latest.get(spotId).stream().map(this::toSummaryPhoto).toList()))
			.toList();
		return new PhotoSummaryResponse(spots);
	}

	/** 명소 바로 옆의 좌표 후기에 붙은 사진을 그 명소의 수와 최근 사진에 더한다. 최근 사진은 같은 순서로 다시 자른다 */
	private void addAdjacentPhotos(List<Long> spotIds, Map<Long, Long> counts, Map<Long, List<ReportMedia>> latest) {
		Map<Long, Long> adjacent = reportDomainService.findAdjacent(adjacentSpots(), new LinkedHashSet<>(spotIds));
		if (adjacent.isEmpty()) {
			return;
		}
		Map<Long, List<ReportMedia>> added = new HashMap<>();
		for (ReportMedia media : mediaDomainService.findVisiblePhotosOfReports(adjacent.keySet())) {
			added.computeIfAbsent(adjacent.get(media.getReport().getId()), id -> new ArrayList<>()).add(media);
		}
		added.forEach((spotId, photos) -> {
			counts.merge(spotId, (long) photos.size(), Long::sum);
			List<ReportMedia> merged = new ArrayList<>(latest.getOrDefault(spotId, List.of()));
			merged.addAll(photos);
			merged.sort(LATEST_FIRST);
			latest.put(spotId, List.copyOf(merged.subList(0, Math.min(PHOTO_SUMMARY_LATEST, merged.size()))));
		});
	}

	/** 다녀온 밤이 늦은 것부터, 같은 밤이면 나중에 올린 것부터. findLatestVisiblePhotosBySpot과 같은 순서다 */
	private static final Comparator<ReportMedia> LATEST_FIRST = Comparator
		.comparing((ReportMedia media) -> media.getReport().getNightDate()).reversed()
		.thenComparing(ReportMedia::getCreatedAt, Comparator.reverseOrder())
		.thenComparing(ReportMedia::getId, Comparator.reverseOrder());

	private PhotoSummaryResponse.Photo toSummaryPhoto(ReportMedia media) {
		return new PhotoSummaryResponse.Photo(
			media.getId(),
			media.getReport().getId(),
			mediaDomainService.publicUrl(media.getObjectKey()),
			mediaDomainService.publicUrl(media.getThumbKey()),
			media.getWidth(),
			media.getHeight(),
			media.getMember().getNickname(),
			media.getReport().getNightDate().toString());
	}

	private Map<Long, MoonStage> moonsOf(List<ObservationReport> reports) {
		return reportDomainService.moonStages(
			reports.stream().map(report -> report.getMember().getId()).distinct().toList());
	}

	private ReportResponse toPublic(ObservationReport report, Map<Long, List<ReportMedia>> media,
		Map<Long, MoonStage> moons) {
		Content content = publicContent(report, media);
		return ReportResponse.from(report, moons.get(report.getMember().getId()), content.text(), content.media());
	}

	private ReportResponse toMine(ObservationReport report, Map<Long, List<ReportMedia>> media,
		Map<Long, MoonStage> moons) {
		Content content = mineContent(report, media);
		return ReportResponse.from(report, moons.get(report.getMember().getId()), content.text(), content.media());
	}

	/**
	 * 남에게 보이는 글과 사진. 가려진 사진은 빼고, 글은 보이는 사진이 있고 가려진 사진이 없을 때만 보인다.
	 * 신고는 사진마다 받는데 글도 그 사진과 함께 신고되는 것으로 보기 때문이다.
	 */
	private Content publicContent(ObservationReport report, Map<Long, List<ReportMedia>> media) {
		List<ReportMedia> attached = media.getOrDefault(report.getId(), List.of());
		List<MediaResponse> visible = attached.stream().filter(ReportMedia::isVisible)
			.map(m -> MediaResponse.from(m, mediaDomainService::publicUrl)).toList();
		boolean anyHidden = attached.stream().anyMatch(ReportMedia::isHidden);
		String text = (!visible.isEmpty() && !anyHidden) ? report.getText() : null;
		return new Content(text, visible);
	}

	/** 내 후기. 글과 가려진 사진도 모두 보인다 */
	private Content mineContent(ObservationReport report, Map<Long, List<ReportMedia>> media) {
		List<MediaResponse> attached = media.getOrDefault(report.getId(), List.of()).stream()
			.map(m -> MediaResponse.from(m, mediaDomainService::publicUrl)).toList();
		return new Content(report.getText(), attached);
	}

	private record Content(String text, List<MediaResponse> media) {
	}
}
