package xyz.ncookie.stargazer.domain.report.domain;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Slice;
import org.springframework.stereotype.Service;

import lombok.RequiredArgsConstructor;
import xyz.ncookie.stargazer.domain.member.entity.Member;
import xyz.ncookie.stargazer.domain.report.entity.MoonStage;
import xyz.ncookie.stargazer.domain.report.entity.ObservationReport;
import xyz.ncookie.stargazer.domain.report.entity.ReportCondition;
import xyz.ncookie.stargazer.domain.report.entity.ReportLocation;
import xyz.ncookie.stargazer.domain.report.entity.ReportOutcome;
import xyz.ncookie.stargazer.domain.report.exception.ReportErrorCode;
import xyz.ncookie.stargazer.domain.report.exception.ReportException;
import xyz.ncookie.stargazer.domain.report.repository.ObservationReportRepository;
import xyz.ncookie.stargazer.domain.spot.entity.ObservationSpot;
import xyz.ncookie.stargazer.global.time.NightDates;

/**
 * 관측 후기의 규칙. 어느 곳의 어느 밤에 남길 수 있는지와, 같은 밤에 다시 남기면 고쳐 쓴다는 것을 지킨다.
 * 근처 후기와 전국 후기를 찾을 때는 남에게 보이는 자리(shown_*)만 쓴다(ReportLocation).
 */
@Service
@RequiredArgsConstructor
public class ReportDomainService {

	// 정책: 장소 화면에 보여 줄 최근 후기의 수. 한 화면에서 훑어볼 만큼으로 정했다
	static final int RECENT_LIMIT = 20;

	// 정책: 근처 후기와 전국 후기의 한 쪽에 싣는 수
	public static final int PAGE_SIZE = 20;

	// 정책: 같은 사람이 같은 밤에 이 거리 안에 다시 남긴 좌표 후기는 같은 자리의 후기로 보고 고쳐 쓴다.
	// 주차장에서 전망대까지 걸어가며 다시 누른 것을 한 번으로 치려는 값이다. 근거 자료는 없다
	// (docs/decisions.md 2026-11-29 "근처 후기와 좌표 후기")
	static final double SAME_PLACE_KM = 1.0;

	// 정책: 근처 후기의 기본 반경과 가장 큰 반경(km). 기본은 이슈 #42에서 정한 5km다
	public static final int DEFAULT_RADIUS_KM = 5;
	public static final int MAX_RADIUS_KM = 30;

	// 정책: 한 사람이 한국 시간 하루에 새로 남길 수 있는 좌표 후기의 수. 같은 자리의 후기를 고쳐 쓰는 것은 세지 않는다.
	// 하룻밤에 서너 곳을 돌아도 넉넉하고, 한 계정이 지도를 점으로 채우지 못할 만큼으로 정했다. 근거 자료는 없다
	// (docs/decisions.md 2026-11-29 "좌표 후기의 남용 막기")
	public static final int DAILY_PLACE_REPORTS = 10;

	// 정책: 지도에서 이름이 같은 지역을 한 표식으로 모으는 칸(도). 약 11km다. 전국에 같은 이름의 동이 여럿이라
	// 이름만으로 모으면 표식이 두 도시 사이에 놓인다. 근거 자료는 없다
	static final double AREA_GROUP_DEGREES = 0.1;

	// 위도 1도의 길이(km). 지구 둘레 40,075km를 360으로 나눈 값이다
	private static final double KM_PER_DEGREE = 111.32;
	// 정책: 프로필의 후기는 한 쪽에 20개, 한 번에 50개까지 달라고 할 수 있다
	static final int PROFILE_PAGE_DEFAULT = 20;
	static final int PROFILE_PAGE_MAX = 50;
	/** 쪽 번호 상한. 쪽 번호 x 크기가 int를 넘으면 JPA가 오류를 내므로 그 앞에서 막는다 */
	static final int PROFILE_PAGE_LIMIT = 10_000;

	private final ObservationReportRepository observationReportRepository;
	private final Clock clock;

	/** 후기를 남길 수 있는 곳인지. 지금 보여 주는 열린 관측지만이다. 체험 시설과 뺀 곳은 아니다 */
	public void validateReportable(ObservationSpot spot) {
		if (!spot.isRecommendable()) {
			throw new ReportException(ReportErrorCode.SPOT_NOT_REPORTABLE, "spotId=" + spot.getId());
		}
	}

	/**
	 * 아직 오지 않은 밤이 아닌지. 지난 밤은 언제든 남긴다(docs/decisions.md 2026-11-29 "근처 후기와 좌표 후기").
	 * 새벽 4시 전에는 지난 저녁에 시작한 밤이 오늘 밤이다(NightDates)
	 */
	public void validateNight(LocalDate nightDate) {
		if (nightDate.isAfter(NightDates.tonight(clock))) {
			throw new ReportException(ReportErrorCode.NIGHT_IN_FUTURE, "nightDate=" + nightDate);
		}
	}

	/**
	 * 좌표 후기를 하루에 남길 수 있는 수를 넘지 않는지. 같은 밤 1km 안의 내 후기를 고쳐 쓰는 것이면 늘 된다.
	 * 한국 시간 오늘 자정부터 새로 만든 후기를 센다. 지운 후기는 세지 않는다.
	 */
	public void validateDailyLimit(Long memberId, double latitude, double longitude, LocalDate nightDate) {
		if (findSamePlace(memberId, latitude, longitude, nightDate).isPresent()) {
			return;
		}
		Instant midnight = clock.instant().atZone(NightDates.ZONE).toLocalDate().atStartOfDay(NightDates.ZONE)
			.toInstant();
		long today = observationReportRepository.countByMember_IdAndSpotIsNullAndCreatedAtGreaterThanEqual(
			memberId, midnight);
		if (today >= DAILY_PLACE_REPORTS) {
			throw new ReportException(ReportErrorCode.DAILY_PLACE_REPORT_LIMIT, "memberId=" + memberId);
		}
	}

	/** 같은 사람이 같은 밤에 이미 남겼으면 그 후기를 고쳐 쓴다. id는 그대로다 */
	public ObservationReport save(Member member, ObservationSpot spot, LocalDate nightDate, ReportOutcome outcome,
		Set<ReportCondition> conditions, String text) {
		return observationReportRepository
			.findByMember_IdAndSpot_IdAndNightDate(member.getId(), spot.getId(), nightDate)
			.map(report -> {
				report.rewrite(outcome, conditions, text, clock.instant());
				return report;
			})
			.orElseGet(() -> observationReportRepository.save(
				new ObservationReport(member, spot, nightDate, outcome, conditions, text, clock.instant())));
	}

	/**
	 * 좌표 후기를 남긴다. 같은 사람이 같은 밤 1km 안에 남긴 좌표 후기가 있으면 가장 가까운 것을 새 자리와 내용으로
	 * 고쳐 쓴다. 새로 만들 때는 하루 상한을 센다. 같은 회원이 동시에 보낸 요청이 둘 다 새로 넣거나 상한을 함께
	 * 넘지 않도록 부르는 쪽에서 회원 줄을 잠가 둔다.
	 */
	public ObservationReport saveAt(Member member, double latitude, double longitude, boolean locationPublic,
		String areaName, LocalDate nightDate, ReportOutcome outcome, Set<ReportCondition> conditions, String text) {
		Optional<ObservationReport> samePlace = findSamePlace(member.getId(), latitude, longitude, nightDate);
		if (samePlace.isPresent()) {
			ObservationReport report = samePlace.get();
			report.moveTo(latitude, longitude, areaName);
			report.changeLocationPublic(locationPublic);
			report.rewrite(outcome, conditions, text, clock.instant());
			return report;
		}
		validateDailyLimit(member.getId(), latitude, longitude, nightDate);
		return observationReportRepository.save(ObservationReport.at(member, latitude, longitude, locationPublic,
			areaName, nightDate, outcome, conditions, text, clock.instant()));
	}

	private Optional<ObservationReport> findSamePlace(Long memberId, double latitude, double longitude,
		LocalDate nightDate) {
		return observationReportRepository.findAllByMember_IdAndSpotIsNullAndNightDate(memberId, nightDate).stream()
			.filter(report -> distanceKm(report, latitude, longitude) <= SAME_PLACE_KM)
			.min(Comparator.comparingDouble(report -> distanceKm(report, latitude, longitude)));
	}

	/** 붙은 사진이 신고로 가려졌을 때 그 후기의 정확한 위치를 남에게서 거둔다 */
	public void withholdLocation(Long reportId) {
		observationReportRepository.findById(reportId).ifPresent(ObservationReport::withholdLocation);
	}

	/** 가려진 사진이 하나도 남지 않았을 때 거둔 위치를 되돌린다 */
	public void releaseLocation(Long reportId) {
		observationReportRepository.findById(reportId).ifPresent(ObservationReport::releaseLocation);
	}

	private static double distanceKm(ObservationReport report, double latitude, double longitude) {
		return ReportLocation.distanceKm(report.getLatitude(), report.getLongitude(), latitude, longitude);
	}

	/** 후기 하나를 닉네임, 명소와 함께. 없으면 404다 */
	public ObservationReport findById(Long reportId) {
		return observationReportRepository.findWithPlaceById(reportId)
			.orElseThrow(() -> new ReportException(ReportErrorCode.REPORT_ID_NOT_FOUND, "reportId=" + reportId));
	}

	/** 남에게 보일 후기 하나. 없거나 연결 해제된 회원의 후기면 404다 */
	public ObservationReport findShownById(Long reportId) {
		ObservationReport report = findById(reportId);
		if (report.getMember().isUnlinked()) {
			throw new ReportException(ReportErrorCode.REPORT_ID_NOT_FOUND, "reportId=" + reportId);
		}
		return report;
	}

	/** 내가 남긴 후기. 없으면 404, 남의 것이면 403이다 */
	public ObservationReport findOwnById(Long memberId, Long reportId) {
		ObservationReport report = findById(reportId);
		if (!report.getMember().getId().equals(memberId)) {
			throw new ReportException(ReportErrorCode.REPORT_FORBIDDEN, "reportId=" + reportId);
		}
		return report;
	}

	/** 고른 것과 글을 바꾼다 */
	public void rewrite(ObservationReport report, ReportOutcome outcome, Set<ReportCondition> conditions, String text) {
		report.rewrite(outcome, conditions, text, clock.instant());
	}

	/** 좌표 후기만 자리와 공개 여부를 바꾼다. 명소 후기의 자리는 명소 좌표다 */
	public void validateMovable(ObservationReport report) {
		if (report.isSpotReport()) {
			throw new ReportException(ReportErrorCode.REPORT_LOCATION_FIXED, "reportId=" + report.getId());
		}
	}

	/**
	 * 남에게 보이는 자리가 중심에서 반경 안인 후기의 한 쪽. 늦은 밤부터다. excludeSpotId가 있으면 그 명소의 후기는 뺀다.
	 */
	public ReportPage findNearby(double latitude, double longitude, int radiusKm, Long excludeSpotId,
		Collection<Long> excludeIds, int page) {
		double latSpan = radiusKm / KM_PER_DEGREE;
		double lonSpan = radiusKm / (KM_PER_DEGREE * Math.max(0.01, Math.cos(Math.toRadians(latitude))));
		// 빈 IN 목록은 SQL 오류라 id로 쓰이지 않는 값을 하나 넣는다
		Collection<Long> excluded = excludeIds.isEmpty() ? List.of(-1L) : excludeIds;
		List<Long> ids = observationReportRepository.findNearbyIds(latitude, longitude,
			latitude - latSpan, latitude + latSpan, longitude - lonSpan, longitude + lonSpan,
			radiusKm * 1000.0, excludeSpotId, excluded, PAGE_SIZE + 1, (long) page * PAGE_SIZE);
		return toPage(ids);
	}

	/**
	 * 이 명소들에 셈하는 좌표 후기. 후기 id에서 명소 id로 가는 맵이다(AdjacentSpots).
	 * 명소들의 자리 둘레에서 정확한 자리가 보이는 좌표 후기를 쿼리 하나로 좁히고, 모든 명소를 놓고 가장 가까운 명소를
	 * 가른 뒤 이 명소들에 든 것만 남긴다. 쿼리는 자리 수와 둘레에 실제로 있는 후기 수만큼 일한다.
	 */
	public Map<Long, Long> findAdjacent(AdjacentSpots spots, Set<Long> spotIds) {
		Map<Long, Long> adjacent = new LinkedHashMap<>();
		List<double[]> anchors = spots.anchorsOf(spotIds);
		if (anchors.isEmpty()) {
			return adjacent;
		}
		StringBuilder json = new StringBuilder("[");
		for (double[] anchor : anchors) {
			if (json.length() > 1) {
				json.append(',');
			}
			json.append('[').append(anchor[0]).append(',').append(anchor[1]).append(']');
		}
		json.append(']');
		List<Object[]> rows = observationReportRepository.findShownCoordinateReportsAround(json.toString(),
			AdjacentSpots.latitudeSpan(), AdjacentSpots.longitudeSpan(anchors));
		for (Object[] row : rows) {
			// 쿼리가 정확한 자리가 보이는 후기만 골랐다
			AdjacentSpots.Candidate candidate = new AdjacentSpots.Candidate(((Number) row[0]).longValue(),
				((Number) row[1]).doubleValue(), ((Number) row[2]).doubleValue(), true);
			spots.spotOf(candidate)
				.filter(spot -> spotIds.contains(spot.id()))
				.ifPresent(spot -> adjacent.put(candidate.reportId(), spot.id()));
		}
		return adjacent;
	}

	/** 전국의 후기 한 쪽. 올라온 순서의 반대로다 */
	public ReportPage findRecentPage(int page) {
		Slice<Long> ids = observationReportRepository.findRecentIds(PageRequest.of(page, PAGE_SIZE));
		ReportPage loaded = toPage(ids.getContent());
		return new ReportPage(loaded.reports(), ids.hasNext());
	}

	/** 한 개를 더 읽어 다음 쪽이 있는지 안다. 읽은 순서를 지킨다 */
	private ReportPage toPage(List<Long> ids) {
		boolean hasNext = ids.size() > PAGE_SIZE;
		List<Long> pageIds = hasNext ? ids.subList(0, PAGE_SIZE) : ids;
		if (pageIds.isEmpty()) {
			return new ReportPage(List.of(), false);
		}
		Map<Long, ObservationReport> byId = new HashMap<>();
		observationReportRepository.findAllWithPlaceByIdIn(pageIds).forEach(r -> byId.put(r.getId(), r));
		return new ReportPage(pageIds.stream().map(byId::get).filter(Objects::nonNull).toList(), hasNext);
	}

	public record ReportPage(List<ObservationReport> reports, boolean hasNext) {
	}

	/**
	 * 지도 레이어. 정확한 자리가 보이는 묶음과, 공개하지 않은 후기를 지역마다 모은 묶음.
	 * 명소 바로 옆의 공개한 좌표 후기는 그 명소의 묶음에 더한다. 명소 후기가 없던 명소면 명소 좌표에 묶음을 새로 둔다.
	 * 묶음은 이미 다 읽으므로 가르는 데 쿼리가 더 들지 않는다.
	 */
	public ReportMap countForMap(AdjacentSpots spots) {
		Map<Long, ShownPoint> bySpot = new LinkedHashMap<>();
		List<ShownPoint> coordinates = new ArrayList<>();
		for (Object[] row : observationReportRepository.countShownPoints()) {
			ShownPoint point = new ShownPoint((Long) row[0], (String) row[1], (Double) row[2], (Double) row[3],
				((Number) row[4]).longValue());
			if (point.spotId() != null) {
				bySpot.merge(point.spotId(), point, ReportDomainService::addCount);
				continue;
			}
			// 이 줄은 위치를 공개했고 거두지 않은 좌표 후기다(countShownPoints)
			Optional<AdjacentSpots.Spot> spot = spots.spotOf(
				new AdjacentSpots.Candidate(null, point.latitude(), point.longitude(), true));
			if (spot.isPresent()) {
				AdjacentSpots.Spot found = spot.get();
				bySpot.merge(found.id(), new ShownPoint(found.id(), found.title(), found.latitude(), found.longitude(),
					point.count()), ReportDomainService::addCount);
			} else {
				coordinates.add(point);
			}
		}
		List<ShownPoint> points = new ArrayList<>(bySpot.values());
		points.addAll(coordinates);

		// 지역 이름이 같고 0.1도 칸도 같은 칸들은 하나로 모으고, 자리는 칸 가운데들의 개수 가중 평균이다.
		// 이름을 모르는 칸은 칸마다 둔다
		Map<String, double[]> named = new LinkedHashMap<>();
		Map<String, String> names = new HashMap<>();
		List<HiddenArea> areas = new ArrayList<>();
		for (Object[] row : observationReportRepository.countHiddenCells()) {
			String name = (String) row[0];
			double lat = (Double) row[1];
			double lon = (Double) row[2];
			long count = ((Number) row[3]).longValue();
			if (name == null) {
				areas.add(new HiddenArea(null, lat, lon, count));
				continue;
			}
			String key = name + "|" + (long) Math.floor(lat / AREA_GROUP_DEGREES) + "|"
				+ (long) Math.floor(lon / AREA_GROUP_DEGREES);
			names.put(key, name);
			double[] sum = named.computeIfAbsent(key, k -> new double[3]);
			sum[0] += lat * count;
			sum[1] += lon * count;
			sum[2] += count;
		}
		named.forEach((key, sum) -> areas.add(new HiddenArea(names.get(key), round4(sum[0] / sum[2]),
			round4(sum[1] / sum[2]), (long) sum[2])));
		return new ReportMap(points, areas);
	}

	private static ShownPoint addCount(ShownPoint kept, ShownPoint added) {
		return new ShownPoint(kept.spotId(), kept.spotTitle(), kept.latitude(), kept.longitude(),
			kept.count() + added.count());
	}

	private static double round4(double value) {
		return Math.round(value * 10_000) / 10_000.0;
	}

	public record ShownPoint(Long spotId, String spotTitle, double latitude, double longitude, long count) {
	}

	public record HiddenArea(String areaName, double latitude, double longitude, long count) {
	}

	public record ReportMap(List<ShownPoint> points, List<HiddenArea> areas) {
	}

	/** 그 밤에 내가 남긴 후기. 없으면 404다 */
	public ObservationReport findOwn(Long memberId, Long spotId, LocalDate nightDate) {
		return observationReportRepository
			.findByMember_IdAndSpot_IdAndNightDate(memberId, spotId, nightDate)
			.orElseThrow(() -> new ReportException(ReportErrorCode.REPORT_NOT_FOUND,
				"spotId=" + spotId + ", nightDate=" + nightDate));
	}

	/** 내 후기를 지운다. 지난 밤의 범위와 상관없이 지울 수 있다. 붙은 사진은 먼저 지워 두어야 한다 */
	public void delete(ObservationReport report) {
		observationReportRepository.delete(report);
	}

	/** 한 명소의 최근 후기. adjacentIds는 그 명소에 셈하는 좌표 후기이고 함께 늦은 밤부터 늘어놓는다 */
	public List<ObservationReport> findRecent(Long spotId, Collection<Long> adjacentIds) {
		if (adjacentIds.isEmpty()) {
			return observationReportRepository.findRecentBySpotId(spotId, PageRequest.of(0, RECENT_LIMIT));
		}
		return observationReportRepository.findRecentBySpotIdOrIdIn(spotId, adjacentIds,
			PageRequest.of(0, RECENT_LIMIT));
	}

	public List<ObservationReport> findMine(Long memberId, Long spotId) {
		return observationReportRepository.findAllByMember_IdAndSpot_IdOrderByNightDateDesc(memberId, spotId);
	}

	/** 한 회원의 후기 한 쪽. 범위 밖의 쪽 번호와 크기는 고쳐 읽는다 */
	public Slice<ObservationReport> findPageOfMember(Long memberId, int page, int size) {
		int safeSize = size < 1 ? PROFILE_PAGE_DEFAULT : Math.min(size, PROFILE_PAGE_MAX);
		return observationReportRepository.findSliceByMemberId(memberId, PageRequest.of(Math.min(Math.max(page, 0), PROFILE_PAGE_LIMIT), safeSize));
	}

	/**
	 * 회원별 다녀온 밤의 수. 같은 밤에 여러 곳을 남겨도 한 밤이고, 7일이 지난 후기도 센다. 후기가 없는 회원은 0이다.
	 * 요청마다 세지만 (member_id, night_date) 색인만 읽고 화면 하나에 회원 스무 명 안쪽이라 값을 따로 저장하지 않는다
	 * (docs/decisions.md 2026-11-29 "다녀온 밤의 달").
	 */
	public Map<Long, Long> countNights(Collection<Long> memberIds) {
		Map<Long, Long> nights = new HashMap<>();
		if (memberIds.isEmpty()) {
			return nights;
		}
		memberIds.forEach(id -> nights.put(id, 0L));
		for (Object[] row : observationReportRepository.countNightsByMemberIds(memberIds)) {
			nights.put((Long) row[0], (Long) row[1]);
		}
		return nights;
	}

	/** 회원별 달 단계 */
	public Map<Long, MoonStage> moonStages(Collection<Long> memberIds) {
		Map<Long, MoonStage> stages = new HashMap<>();
		countNights(memberIds).forEach((id, nights) -> stages.put(id, MoonStage.of(nights)));
		return stages;
	}

	/** 고른 것별 개수. 아무도 고르지 않은 것도 0으로 들어 있다. adjacentIds는 그 명소에 셈하는 좌표 후기다 */
	public Map<ReportOutcome, Long> countByOutcome(Long spotId, Collection<Long> adjacentIds) {
		Map<ReportOutcome, Long> counts = new EnumMap<>(ReportOutcome.class);
		for (ReportOutcome outcome : ReportOutcome.values()) {
			counts.put(outcome, 0L);
		}
		for (Object[] row : observationReportRepository.countByOutcome(spotId)) {
			counts.merge((ReportOutcome) row[0], (Long) row[1], Long::sum);
		}
		if (!adjacentIds.isEmpty()) {
			for (Object[] row : observationReportRepository.countByOutcomeIdIn(adjacentIds)) {
				counts.merge((ReportOutcome) row[0], (Long) row[1], Long::sum);
			}
		}
		return counts;
	}

	/** 탈퇴한 회원의 후기를 모두 지운다 */
	public void deleteAllByMemberId(Long memberId) {
		observationReportRepository.deleteAllByMemberId(memberId);
	}
}
