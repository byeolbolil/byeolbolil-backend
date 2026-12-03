package xyz.ncookie.stargazer.domain.media.domain;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Collection;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import xyz.ncookie.stargazer.domain.media.entity.FlagReason;
import xyz.ncookie.stargazer.domain.media.entity.MediaKind;
import xyz.ncookie.stargazer.domain.media.entity.MediaStatus;
import xyz.ncookie.stargazer.domain.media.entity.MediaUploadGrant;
import xyz.ncookie.stargazer.domain.media.entity.ReportMedia;
import xyz.ncookie.stargazer.domain.media.entity.ReportMedia.GearSnapshot;
import xyz.ncookie.stargazer.domain.media.entity.ReportMedia.ShotInfo;
import xyz.ncookie.stargazer.domain.media.entity.ReportMediaFlag;
import xyz.ncookie.stargazer.domain.media.exception.MediaErrorCode;
import xyz.ncookie.stargazer.domain.media.exception.MediaException;
import xyz.ncookie.stargazer.domain.media.repository.MediaUploadGrantRepository;
import xyz.ncookie.stargazer.domain.media.repository.ReportMediaFlagRepository;
import xyz.ncookie.stargazer.domain.media.repository.ReportMediaRepository;
import xyz.ncookie.stargazer.domain.media.storage.MediaStorage;
import xyz.ncookie.stargazer.domain.media.storage.MediaStorage.PresignedUpload;
import xyz.ncookie.stargazer.domain.media.storage.MediaStorage.StoredObject;
import xyz.ncookie.stargazer.domain.member.entity.Member;
import xyz.ncookie.stargazer.domain.report.entity.ObservationReport;
import xyz.ncookie.stargazer.global.time.NightDates;

/**
 * 후기에 붙는 사진과 영상의 규칙. 개수와 크기, 형식, 완료 확인, 신고와 가리기를 지킨다.
 * 값은 모두 정책값이다(docs/decisions.md 2026-11-29 "사진과 영상 후기").
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MediaDomainService {

	// 정책: 후기 하나에 사진과 영상을 합쳐 20개. 한 밤에 찍은 사진을 한 번에 올릴 만큼이다
	// (docs/decisions.md 2026-12-01 "후기 하나에 붙이는 사진 수")
	public static final int MAX_PER_REPORT = 20;
	// 정책: 한 사람이 하루(한국 시간 자정부터)에 올리는 사진 60장(후기 셋을 가득 채울 만큼), 영상 다섯 개
	public static final int DAILY_PHOTOS = 60;
	public static final int DAILY_VIDEOS = 5;
	// 정책: 사진은 긴 변 2048px JPEG 한 장 3MB, 영상은 원본 50MB
	public static final long PHOTO_MAX_BYTES = 3L * 1024 * 1024;
	public static final long VIDEO_MAX_BYTES = 50L * 1024 * 1024;
	// 정책: 목록용 작은 사진(긴 변 480px)과 영상의 첫 화면. 480px JPEG는 대개 100KB 안쪽이라 넉넉히 잡았다
	public static final long THUMB_MAX_BYTES = 512L * 1024;
	// 정책: 영상은 30초까지. 브라우저가 읽는 길이는 30.03초처럼 조금 넘게 나올 때가 있어 0.5초를 봐준다
	public static final double VIDEO_MAX_SECONDS = 30.0;
	static final double VIDEO_DURATION_TOLERANCE = 0.5;
	// 정책: 신고가 세 건 쌓이면 가린다
	public static final int HIDE_THRESHOLD = 3;
	// 정책: 업로드 주소는 15분 쓴다. 50MB를 느린 모바일 회선으로 올려도 남는 시간이다
	public static final Duration UPLOAD_URL_TTL = Duration.ofMinutes(15);
	// 이슈에 적은 대로 완료되지 않은 업로드는 하루 뒤 지운다
	public static final Duration PENDING_TTL = Duration.ofHours(24);

	public static final String JPEG = "image/jpeg";
	private static final Map<String, String> VIDEO_EXTENSIONS = Map.of("video/mp4", "mp4", "video/quicktime", "mov");

	private final ReportMediaRepository mediaRepository;
	private final ReportMediaFlagRepository flagRepository;
	private final MediaUploadGrantRepository grantRepository;
	private final MediaStorage storage;
	private final Clock clock;

	public void validateStorageEnabled() {
		if (!storage.enabled()) {
			throw new MediaException(MediaErrorCode.MEDIA_DISABLED);
		}
	}

	/** 형식과 크기와 길이. 사진은 브라우저가 다시 저장한 JPEG만, 영상은 MP4와 MOV만 받는다 */
	public void validateFile(MediaKind kind, String contentType, long size, long thumbSize, Double durationSeconds) {
		String type = contentType == null ? "" : contentType.toLowerCase();
		boolean typeOk = (kind == MediaKind.PHOTO) ? JPEG.equals(type) : VIDEO_EXTENSIONS.containsKey(type);
		if (!typeOk) {
			throw new MediaException(MediaErrorCode.MEDIA_TYPE_UNSUPPORTED, "contentType=" + contentType);
		}
		long max = (kind == MediaKind.PHOTO) ? PHOTO_MAX_BYTES : VIDEO_MAX_BYTES;
		if (size > max || thumbSize > THUMB_MAX_BYTES) {
			throw new MediaException(MediaErrorCode.MEDIA_TOO_LARGE, "size=" + size + ", thumbSize=" + thumbSize);
		}
		if (kind == MediaKind.VIDEO
			&& (durationSeconds == null || durationSeconds > VIDEO_MAX_SECONDS + VIDEO_DURATION_TOLERANCE)) {
			throw new MediaException(MediaErrorCode.VIDEO_TOO_LONG, "durationSeconds=" + durationSeconds);
		}
	}

	/** 후기 하나에 20개까지. 올리는 중인 것도 센다. 하루 개수와 같이 회원 줄을 잠근 뒤 부른다 */
	public void validateReportSlots(Long reportId) {
		if (mediaRepository.countByReport_Id(reportId) >= MAX_PER_REPORT) {
			throw new MediaException(MediaErrorCode.MEDIA_LIMIT_PER_REPORT, "reportId=" + reportId);
		}
	}

	/**
	 * 한국 시간 오늘 자정부터 받은 업로드 주소의 수로 센다. 지운 사진의 주소도 센다. 올렸다 지우기를 되풀이해 한도를
	 * 넘기지 못하게 하려는 것이다. 같은 회원의 요청이 동시에 와도 세고 나서 쓰는 사이에 끼어들지 않게, 부르는 쪽이 회원
	 * 줄을 잠근 뒤 불러야 한다.
	 */
	public void validateDailyLimit(Long memberId, MediaKind kind) {
		Instant midnight = LocalDate.now(clock.withZone(NightDates.ZONE)).atStartOfDay(NightDates.ZONE).toInstant();
		long today = grantRepository.countByMemberIdAndKindAndIssuedAtGreaterThanEqual(memberId, kind, midnight);
		if (kind == MediaKind.PHOTO && today >= DAILY_PHOTOS) {
			throw new MediaException(MediaErrorCode.DAILY_PHOTO_LIMIT, "memberId=" + memberId);
		}
		if (kind == MediaKind.VIDEO && today >= DAILY_VIDEOS) {
			throw new MediaException(MediaErrorCode.DAILY_VIDEO_LIMIT, "memberId=" + memberId);
		}
	}

	/** 올릴 자리를 만든다. 열쇠는 추측할 수 없게 UUID로 짓는다 */
	public ReportMedia create(ObservationReport report, Member member, MediaKind kind, String contentType,
		long size, long thumbSize, int width, int height, Double durationSeconds, ShotInfo shot, GearSnapshot gear) {
		String type = contentType.toLowerCase();
		String base = "reports/" + report.getId() + "/" + UUID.randomUUID();
		String extension = (kind == MediaKind.PHOTO) ? "jpg" : VIDEO_EXTENSIONS.get(type);
		Instant now = clock.instant();
		ReportMedia media = mediaRepository.save(new ReportMedia(report, member, kind, base + "." + extension,
			base + "-s.jpg", type, size, thumbSize, width, height, kind == MediaKind.VIDEO ? durationSeconds : null,
			shot, gear, now));
		grantRepository.save(new MediaUploadGrant(member.getId(), kind, media.getObjectKey(), media.getThumbKey(), now,
			now.plus(UPLOAD_URL_TTL)));
		return media;
	}

	public PresignedUpload presignMain(ReportMedia media) {
		return storage.presignPut(media.getObjectKey(), media.getContentType(), media.getSizeBytes(), UPLOAD_URL_TTL);
	}

	public PresignedUpload presignThumb(ReportMedia media) {
		return storage.presignPut(media.getThumbKey(), JPEG, media.getThumbSizeBytes(), UPLOAD_URL_TTL);
	}

	/**
	 * 올라간 두 파일을 HEAD로 확인한다. 둘 다 있고 알려 준 크기와 형식이면 READY로 바꾼다.
	 * 하나라도 아직 없으면 NOT_UPLOADED로 그대로 두어 다시 알릴 수 있게 하고, 다르면 MISMATCH다.
	 */
	public CompletionCheck check(ReportMedia media) {
		if (media.isReady()) {
			return CompletionCheck.READY;
		}
		Optional<StoredObject> main = storage.head(media.getObjectKey());
		Optional<StoredObject> thumb = storage.head(media.getThumbKey());
		if (main.isEmpty() || thumb.isEmpty()) {
			return CompletionCheck.NOT_UPLOADED;
		}
		if (!matches(main.get(), media.getSizeBytes(), media.getContentType())
			|| !matches(thumb.get(), media.getThumbSizeBytes(), JPEG)) {
			return CompletionCheck.MISMATCH;
		}
		media.complete(clock.instant());
		return CompletionCheck.READY;
	}

	private static boolean matches(StoredObject stored, long size, String contentType) {
		return stored.size() == size && stored.contentType() != null
			&& stored.contentType().toLowerCase().startsWith(contentType);
	}

	public enum CompletionCheck {
		READY, NOT_UPLOADED, MISMATCH
	}

	public ReportMedia findById(Long mediaId) {
		return mediaRepository.findById(mediaId)
			.orElseThrow(() -> new MediaException(MediaErrorCode.MEDIA_NOT_FOUND, "mediaId=" + mediaId));
	}

	/** 내가 올린 것. 없으면 404, 남의 것이면 403이다 */
	public ReportMedia findMine(Long memberId, Long mediaId) {
		ReportMedia media = findById(mediaId);
		if (!media.getMember().getId().equals(memberId)) {
			throw new MediaException(MediaErrorCode.MEDIA_FORBIDDEN, "mediaId=" + mediaId);
		}
		return media;
	}

	/** 한 회원의 남에게 보이는 사진 수. 가려진 것과 올리는 중인 것, 영상은 세지 않는다 */
	public long countVisiblePhotos(Long memberId) {
		return mediaRepository.countVisibleByMemberId(memberId, MediaKind.PHOTO, MediaStatus.READY);
	}

	/** 명소별 남에게 보이는 사진 수. 사진이 없는 명소는 들어 있지 않다 */
	public Map<Long, Long> countVisiblePhotosBySpot(Collection<Long> spotIds) {
		Map<Long, Long> counts = new HashMap<>();
		for (Object[] row : mediaRepository.countVisibleBySpotIds(spotIds, MediaKind.PHOTO, MediaStatus.READY)) {
			counts.put(((Number) row[0]).longValue(), ((Number) row[1]).longValue());
		}
		return counts;
	}

	/**
	 * 명소별로 남에게 보이는 사진 가운데 다녀온 밤이 늦은 것부터 limit개. 같은 밤이면 나중에 올린 것이 먼저다.
	 * 쿼리는 명소 수와 상관없이 둘이다. 후기와 올린 사람을 함께 읽어 둔다.
	 */
	public Map<Long, List<ReportMedia>> findLatestVisiblePhotosBySpot(Collection<Long> spotIds, int limit) {
		Map<Long, List<ReportMedia>> bySpot = new HashMap<>();
		List<Object[]> rows = mediaRepository.findLatestVisibleIdsBySpotIds(spotIds, limit);
		if (rows.isEmpty()) {
			return bySpot;
		}
		Map<Long, ReportMedia> loaded = new HashMap<>();
		mediaRepository.findAllWithReportAndMemberByIdIn(
			rows.stream().map(row -> ((Number) row[0]).longValue()).toList())
			.forEach(media -> loaded.put(media.getId(), media));
		for (Object[] row : rows) {
			bySpot.computeIfAbsent(((Number) row[1]).longValue(), id -> new java.util.ArrayList<>())
				.add(loaded.get(((Number) row[0]).longValue()));
		}
		return bySpot;
	}

	/**
	 * 후기 여럿에 붙은 남에게 보이는 사진. 후기와 올린 사람을 함께 읽는다. 순서는 정하지 않는다.
	 * 후기 하나에 붙는 것이 MAX_PER_REPORT개까지라 후기 수의 그 배수를 넘지 않는다.
	 */
	public List<ReportMedia> findVisiblePhotosOfReports(Collection<Long> reportIds) {
		if (reportIds.isEmpty()) {
			return List.of();
		}
		return mediaRepository.findVisibleWithReportAndMemberByReportIds(reportIds, MediaKind.PHOTO, MediaStatus.READY);
	}

	/** 후기 여럿에 붙은 완료된 것을 후기별로 묶는다. 가린 것도 들어 있다 */
	public Map<Long, List<ReportMedia>> findReadyByReport(Collection<Long> reportIds) {
		Map<Long, List<ReportMedia>> byReport = new HashMap<>();
		if (reportIds.isEmpty()) {
			return byReport;
		}
		for (ReportMedia media : mediaRepository.findAllByReportIdsAndStatus(reportIds, MediaStatus.READY)) {
			byReport.computeIfAbsent(media.getReport().getId(), id -> new java.util.ArrayList<>()).add(media);
		}
		return byReport;
	}

	/**
	 * 신고를 받는다. 남에게 보이는 것만, 남이 올린 것만, 한 사람이 한 번만이다. 세 건이 쌓이면 가린다.
	 * 가렸으면 true를 돌려준다.
	 */
	public boolean flag(ReportMedia media, Member member, FlagReason reason) {
		if (!media.isVisible()) {
			throw new MediaException(MediaErrorCode.MEDIA_NOT_FOUND, "mediaId=" + media.getId());
		}
		if (media.getMember().getId().equals(member.getId())) {
			throw new MediaException(MediaErrorCode.CANNOT_FLAG_OWN, "mediaId=" + media.getId());
		}
		if (flagRepository.existsByMedia_IdAndMember_Id(media.getId(), member.getId())) {
			throw new MediaException(MediaErrorCode.FLAG_DUPLICATED, "mediaId=" + media.getId());
		}
		try {
			flagRepository.saveAndFlush(new ReportMediaFlag(media, member, reason, clock.instant()));
		} catch (DataIntegrityViolationException duplicate) {
			throw new MediaException(MediaErrorCode.FLAG_DUPLICATED, "mediaId=" + media.getId());
		}
		mediaRepository.incrementFlagCount(media.getId());
		return mediaRepository.hideIfFlagged(media.getId(), HIDE_THRESHOLD) > 0;
	}

	public List<ReportMedia> findHidden() {
		return mediaRepository.findAllHidden();
	}

	/** 사진 여럿의 사유별 신고 수 */
	public Map<Long, Map<FlagReason, Long>> countFlags(Collection<Long> mediaIds) {
		Map<Long, Map<FlagReason, Long>> counts = new HashMap<>();
		if (mediaIds.isEmpty()) {
			return counts;
		}
		for (Object[] row : flagRepository.countByReason(mediaIds)) {
			counts.computeIfAbsent((Long) row[0], id -> new EnumMap<>(FlagReason.class))
				.put((FlagReason) row[1], (Long) row[2]);
		}
		return counts;
	}

	/** 관리자가 되살린다. 쌓인 신고를 비워 같은 신고로 바로 다시 가려지지 않게 한다 */
	public void restore(ReportMedia media) {
		flagRepository.deleteAllByMediaIds(List.of(media.getId()));
		ReportMedia fresh = findById(media.getId());
		fresh.restore();
	}

	/** 그 후기에 가려진 사진이 남아 있는지 */
	public boolean hasHidden(Long reportId) {
		return mediaRepository.existsByReport_IdAndHiddenTrue(reportId);
	}

	public void delete(ReportMedia media) {
		deleteAll(List.of(media));
	}

	public void deleteAllOfReport(Long reportId) {
		deleteAll(mediaRepository.findAllByReport_Id(reportId));
	}

	/** 탈퇴한 회원이 올린 것과 그 회원이 한 신고를 모두 지운다 */
	public void deleteAllByMemberId(Long memberId) {
		flagRepository.deleteAllByMemberId(memberId);
		deleteAll(mediaRepository.findAllByMember_Id(memberId));
	}

	/** 하루 넘게 완료되지 않은 업로드를 지운다. 지운 수를 돌려준다 */
	public int deleteStalePending() {
		List<ReportMedia> stale = mediaRepository.findAllByStatusAndCreatedAtBefore(
			MediaStatus.PENDING, clock.instant().minus(PENDING_TTL));
		deleteAll(stale);
		return stale.size();
	}

	/**
	 * 업로드 주소가 끝났는데 사진 줄이 없는 열쇠의 파일을 한 번 더 지운다. 사진을 지운 뒤 아직 살아 있던 주소로 올린
	 * 파일을 치우는 것이다. 주소가 끝난 뒤에는 아무도 올리지 못하므로 한 번 확인하면 된다. 하루가 지난 기록은 하루
	 * 개수에 더는 들지 않으므로 지운다. 지운 파일 수를 돌려준다.
	 */
	public int sweepExpiredGrants() {
		Instant now = clock.instant();
		List<String> orphanKeys = new java.util.ArrayList<>();
		for (MediaUploadGrant grant : grantRepository.findAllBySweptFalseAndExpiresAtBefore(now)) {
			if (!mediaRepository.existsByObjectKey(grant.getObjectKey())) {
				orphanKeys.add(grant.getObjectKey());
				orphanKeys.add(grant.getThumbKey());
			}
			grant.markSwept();
		}
		grantRepository.deleteAllIssuedBefore(now.minus(PENDING_TTL));
		deleteObjectsAfterCommit(orphanKeys);
		return orphanKeys.size() / 2;
	}

	/** 줄과 신고를 지우고, 저장소의 파일은 트랜잭션이 커밋된 뒤에 지운다. 되돌려진 삭제가 파일만 지우는 일을 막는다 */
	private void deleteAll(List<ReportMedia> media) {
		if (media.isEmpty()) {
			return;
		}
		List<Long> ids = media.stream().map(ReportMedia::getId).toList();
		List<String> keys = media.stream().flatMap(m -> java.util.stream.Stream.of(m.getObjectKey(), m.getThumbKey()))
			.toList();
		flagRepository.deleteAllByMediaIds(ids);
		mediaRepository.deleteAllByIdInBatch(ids);
		deleteObjectsAfterCommit(keys);
	}

	private void deleteObjectsAfterCommit(List<String> keys) {
		Runnable deleteObjects = () -> keys.forEach(key -> {
			try {
				storage.delete(key);
			} catch (RuntimeException e) {
				// 파일이 남아도 줄이 없으면 아무도 볼 수 없다. 저장 공간만 조금 쓴다
				log.warn("저장소 파일을 지우지 못했다: {}", key, e);
			}
		});
		if (TransactionSynchronizationManager.isSynchronizationActive()) {
			TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
				@Override
				public void afterCommit() {
					deleteObjects.run();
				}
			});
		} else {
			deleteObjects.run();
		}
	}

	public String publicUrl(String key) {
		return storage.publicUrl(key);
	}
}
