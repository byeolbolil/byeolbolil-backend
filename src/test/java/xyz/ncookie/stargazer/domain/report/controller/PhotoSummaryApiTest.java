package xyz.ncookie.stargazer.domain.report.controller;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.stream.IntStream;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

import com.jayway.jsonpath.JsonPath;

import xyz.ncookie.stargazer.domain.bookmark.repository.BookmarkRepository;
import xyz.ncookie.stargazer.domain.gear.repository.GearSetRepository;
import xyz.ncookie.stargazer.domain.media.domain.MediaDomainService;
import xyz.ncookie.stargazer.domain.media.entity.MediaKind;
import xyz.ncookie.stargazer.domain.media.entity.ReportMedia;
import xyz.ncookie.stargazer.domain.media.repository.MediaUploadGrantRepository;
import xyz.ncookie.stargazer.domain.media.repository.ReportMediaFlagRepository;
import xyz.ncookie.stargazer.domain.media.repository.ReportMediaRepository;
import xyz.ncookie.stargazer.domain.member.entity.Member;
import xyz.ncookie.stargazer.domain.member.repository.MemberRepository;
import xyz.ncookie.stargazer.domain.report.entity.ObservationReport;
import xyz.ncookie.stargazer.domain.report.entity.ReportOutcome;
import xyz.ncookie.stargazer.domain.report.repository.ObservationReportRepository;
import xyz.ncookie.stargazer.domain.spot.repository.ObservationRepository;
import xyz.ncookie.stargazer.support.IntegrationTestSupport;

/**
 * GET /api/v1/reports/photos/summary 의 규칙을 고정한다. 사진 줄은 서비스가 만드는 그대로 저장소에 둔다.
 * 1, 2, 3번은 data.sql의 명소이고, 사진이 없는 명소로 3번을 쓴다.
 */
class PhotoSummaryApiTest extends IntegrationTestSupport {

	private static final String URI = "/api/v1/reports/photos/summary";

	@Autowired
	private MemberRepository memberRepository;
	@Autowired
	private BookmarkRepository bookmarkRepository;
	@Autowired
	private ObservationRepository spotRepository;
	@Autowired
	private ObservationReportRepository reportRepository;
	@Autowired
	private ReportMediaRepository mediaRepository;
	@Autowired
	private ReportMediaFlagRepository flagRepository;
	@Autowired
	private MediaUploadGrantRepository grantRepository;
	@Autowired
	private GearSetRepository gearSetRepository;
	@Autowired
	private MediaDomainService mediaDomainService;
	@Autowired
	private PlatformTransactionManager transactionManager;

	private Member alice;
	private Member bob;
	private int seconds;

	@BeforeEach
	void setUp() {
		clearTables();
		alice = memberRepository.save(Member.local("summary-a@example.com", "password", "별지기"));
		bob = memberRepository.save(Member.local("summary-b@example.com", "password", "구경꾼"));
		seconds = 0;
		clock.setTo(Instant.parse("2026-11-28T12:00:00Z"));
	}

	@AfterEach
	void tearDown() {
		clearTables();
	}

	private void clearTables() {
		flagRepository.deleteAllInBatch();
		mediaRepository.deleteAllInBatch();
		grantRepository.deleteAllInBatch();
		gearSetRepository.deleteAllInBatch();
		reportRepository.deleteAllInBatch();
		bookmarkRepository.deleteAllInBatch();
		memberRepository.deleteAllInBatch();
	}

	@Test
	@DisplayName("로그인 없이 명소별 수와 최근 사진을 준다. 사진 객체는 계약의 필드를 모두 가진다")
	void returnsSpotsWithoutLogin() {
		ObservationReport report = report(alice, 1, "2026-11-27");
		ReportMedia photo = photo(report, alice);

		MvcTestResult result = mvc.get().uri(URI + "?spotIds=1,2").exchange();

		assertThat(result).hasStatusOk();
		String body = body(result);
		assertThat(JsonPath.<List<?>>read(body, "$.data.spots")).hasSize(1);
		assertThat(JsonPath.<Integer>read(body, "$.data.spots[0].spotId")).isEqualTo(1);
		assertThat(JsonPath.<Integer>read(body, "$.data.spots[0].photoCount")).isEqualTo(1);
		String path = "$.data.spots[0].latest[0]";
		assertThat(JsonPath.<Number>read(body, path + ".mediaId").longValue()).isEqualTo(photo.getId());
		assertThat(JsonPath.<Number>read(body, path + ".reportId").longValue()).isEqualTo(report.getId());
		assertThat(JsonPath.<String>read(body, path + ".url")).isEqualTo(mediaDomainService.publicUrl(photo.getObjectKey()));
		assertThat(JsonPath.<String>read(body, path + ".thumbUrl"))
			.isEqualTo(mediaDomainService.publicUrl(photo.getThumbKey()));
		assertThat(JsonPath.<Integer>read(body, path + ".width")).isEqualTo(2048);
		assertThat(JsonPath.<Integer>read(body, path + ".height")).isEqualTo(1365);
		assertThat(JsonPath.<String>read(body, path + ".nickname")).isEqualTo("별지기");
		assertThat(JsonPath.<String>read(body, path + ".nightDate")).isEqualTo("2026-11-27");
	}

	@Test
	@DisplayName("여러 명소를 보낸 순서대로 담고, 사진이 없는 명소와 없는 명소 번호는 뺀다")
	void skipsSpotsWithoutPhotos() {
		photo(report(alice, 2, "2026-11-27"), alice);
		photo(report(alice, 1, "2026-11-27"), alice);
		photo(report(bob, 1, "2026-11-26"), bob);

		String body = body(mvc.get().uri(URI + "?spotIds=3,1,999999,2,1").exchange());

		assertThat(JsonPath.<List<Integer>>read(body, "$.data.spots[*].spotId")).containsExactly(1, 2);
		assertThat(JsonPath.<List<Integer>>read(body, "$.data.spots[*].photoCount")).containsExactly(2, 1);
	}

	@Test
	@DisplayName("가려진 사진, 올리는 중인 사진, 영상, 좌표 후기의 사진은 세지도 싣지도 않는다")
	void leavesOutWhatOthersCannotSee() {
		ObservationReport report = report(alice, 1, "2026-11-27");
		ReportMedia visible = photo(report, alice);
		ReportMedia hidden = photo(report, alice);
		hide(hidden);
		pending(report, alice);
		video(report, alice);
		ObservationReport coordinate = reportRepository.save(ObservationReport.at(alice, 37.6, 128.7, true, "강릉시",
			LocalDate.parse("2026-11-27"), ReportOutcome.CLEAR, Set.of(), null, clock.instant()));
		photo(coordinate, alice);

		String body = body(mvc.get().uri(URI + "?spotIds=1").exchange());

		assertThat(JsonPath.<Integer>read(body, "$.data.spots[0].photoCount")).isEqualTo(1);
		assertThat(JsonPath.<List<Number>>read(body, "$.data.spots[0].latest[*].mediaId"))
			.extracting(Number::longValue).containsExactly(visible.getId());
	}

	@Test
	@DisplayName("명소에서 60m 안에 위치를 공개해 남긴 좌표 후기의 사진은 그 명소의 사진으로 센다. 공개하지 않았으면 세지 않는다")
	void countsPhotosOfAdjacentCoordinateReports() {
		// 안반데기(37.62633, 128.73942)에서 북쪽으로 약 60m
		ReportMedia spotPhoto = photo(report(alice, 1, "2026-11-25"), alice);
		ObservationReport adjacent = reportRepository.save(ObservationReport.at(bob, 37.62687, 128.73942, true,
			"강릉시 왕산면", LocalDate.parse("2026-11-27"), ReportOutcome.CLEAR, Set.of(), null, clock.instant()));
		ReportMedia adjacentPhoto = photo(adjacent, bob);
		hide(photo(adjacent, bob));
		ObservationReport hiddenLocation = reportRepository.save(ObservationReport.at(alice, 37.62687, 128.73942,
			false, "강릉시 왕산면", LocalDate.parse("2026-11-28"), ReportOutcome.CLEAR, Set.of(), null, clock.instant()));
		photo(hiddenLocation, alice);

		String body = body(mvc.get().uri(URI + "?spotIds=1,2").exchange());

		assertThat(JsonPath.<List<Integer>>read(body, "$.data.spots[*].spotId")).containsExactly(1);
		assertThat(JsonPath.<Integer>read(body, "$.data.spots[0].photoCount")).isEqualTo(2);
		assertThat(JsonPath.<List<Number>>read(body, "$.data.spots[0].latest[*].mediaId"))
			.extracting(Number::longValue).containsExactly(adjacentPhoto.getId(), spotPhoto.getId());
		assertThat(JsonPath.<String>read(body, "$.data.spots[0].latest[0].nickname")).isEqualTo("구경꾼");
	}

	@Test
	@DisplayName("사진이 가려지면 그 명소는 응답에서 사라진다")
	void spotDisappearsWhenOnlyPhotoIsHidden() {
		hide(photo(report(alice, 1, "2026-11-27"), alice));

		String body = body(mvc.get().uri(URI + "?spotIds=1").exchange());

		assertThat(JsonPath.<List<?>>read(body, "$.data.spots")).isEmpty();
	}

	@Test
	@DisplayName("latest는 다녀온 밤이 늦은 순서이고 같은 밤이면 나중에 올린 것이 먼저다. 다섯 개까지, 수는 전체다")
	void ordersByNightThenUploadAndCapsAtFive() {
		// 밤 11-20에 둘, 11-25에 하나, 11-27에 둘(같은 밤), 11-10에 둘. 올린 순서는 일부러 밤 순서와 다르게 둔다
		ReportMedia n20a = photo(report(alice, 1, "2026-11-20"), alice);
		ReportMedia n27a = photo(report(alice, 1, "2026-11-27"), alice);
		ReportMedia n10 = photo(report(alice, 1, "2026-11-10"), alice);
		ReportMedia n27b = photo(report(bob, 1, "2026-11-27"), bob);
		ReportMedia n25 = photo(report(bob, 1, "2026-11-25"), bob);
		ReportMedia n20b = photo(report(bob, 1, "2026-11-20"), bob);
		photo(report(bob, 1, "2026-11-01"), bob);

		String body = body(mvc.get().uri(URI + "?spotIds=1").exchange());

		assertThat(JsonPath.<Integer>read(body, "$.data.spots[0].photoCount")).isEqualTo(7);
		assertThat(JsonPath.<List<Number>>read(body, "$.data.spots[0].latest[*].mediaId"))
			.extracting(Number::longValue)
			.containsExactly(n27b.getId(), n27a.getId(), n25.getId(), n20b.getId(), n20a.getId());
		assertThat(n10.getId()).isNotNull();
	}

	@Test
	@DisplayName("명소마다 따로 다섯 개로 자른다")
	void capsEachSpotSeparately() {
		for (int i = 0; i < 6; i++) {
			photo(report(alice, 1, "2026-11-0" + (i + 1)), alice);
			photo(report(alice, 2, "2026-11-0" + (i + 1)), alice);
		}

		String body = body(mvc.get().uri(URI + "?spotIds=1,2").exchange());

		assertThat(JsonPath.<Integer>read(body, "$.data.spots[0].latest.length()")).isEqualTo(5);
		assertThat(JsonPath.<Integer>read(body, "$.data.spots[1].latest.length()")).isEqualTo(5);
		assertThat(JsonPath.<Integer>read(body, "$.data.spots[1].photoCount")).isEqualTo(6);
	}

	@Test
	@DisplayName("명소 50개까지는 받고, 중복은 세지 않는다")
	void acceptsFiftySpotsAndIgnoresDuplicates() {
		photo(report(alice, 1, "2026-11-27"), alice);
		String fifty = String.join(",", IntStream.rangeClosed(1, 50).mapToObj(Integer::toString).toList());
		String withDuplicates = fifty + "," + fifty;

		assertThat(mvc.get().uri(URI + "?spotIds=" + fifty).exchange()).hasStatusOk();
		assertThat(mvc.get().uri(URI + "?spotIds=" + withDuplicates).exchange()).hasStatusOk();
	}

	@Test
	@DisplayName("spotIds가 없거나 비었거나 숫자가 아니거나 50개를 넘으면 400이다")
	void rejectsBadInput() {
		String fiftyOne = String.join(",", IntStream.rangeClosed(1, 51).mapToObj(Integer::toString).toList());

		assertThat(mvc.get().uri(URI).exchange()).hasStatus(400);
		assertThat(mvc.get().uri(URI + "?spotIds=").exchange()).hasStatus(400);
		assertThat(mvc.get().uri(URI + "?spotIds=,").exchange()).hasStatus(400);
		assertThat(mvc.get().uri(URI + "?spotIds=1,,2").exchange()).hasStatus(400);
		assertThat(mvc.get().uri(URI + "?spotIds=1,abc").exchange()).hasStatus(400);
		assertThat(mvc.get().uri(URI + "?spotIds=0").exchange()).hasStatus(400);
		assertThat(mvc.get().uri(URI + "?spotIds=-3").exchange()).hasStatus(400);
		MvcTestResult tooMany = mvc.get().uri(URI + "?spotIds=" + fiftyOne).exchange();
		assertThat(tooMany).hasStatus(400);
		assertThat(JsonPath.<Boolean>read(body400(tooMany), "$.success")).isFalse();
	}

	// ---- 도우미

	private ObservationReport report(Member who, long spotId, String night) {
		return reportRepository.save(new ObservationReport(who, spotRepository.findById(spotId).orElseThrow(),
			LocalDate.parse(night), ReportOutcome.CLEAR, Set.of(), null, clock.instant()));
	}

	/** 올리기가 끝난 사진. 올린 시각이 겹치지 않게 호출마다 1초씩 늦춘다 */
	private ReportMedia photo(ObservationReport report, Member who) {
		ReportMedia media = pending(report, who);
		media.complete(clock.instant());
		return mediaRepository.save(media);
	}

	private ReportMedia pending(ObservationReport report, Member who) {
		clock.setTo(Instant.parse("2026-11-28T12:00:00Z").plusSeconds(++seconds));
		return mediaDomainService.create(report, who, MediaKind.PHOTO, "image/jpeg", 1_843_200, 61_440, 2048, 1365,
			null, ReportMedia.ShotInfo.EMPTY, ReportMedia.GearSnapshot.NONE);
	}

	private void video(ObservationReport report, Member who) {
		clock.setTo(Instant.parse("2026-11-28T12:00:00Z").plusSeconds(++seconds));
		ReportMedia media = mediaDomainService.create(report, who, MediaKind.VIDEO, "video/mp4", 20_000_000, 50_000,
			1920, 1080, 12.0, ReportMedia.ShotInfo.EMPTY, ReportMedia.GearSnapshot.NONE);
		media.complete(clock.instant());
		mediaRepository.save(media);
	}

	/** 신고가 기준만큼 쌓여 가려진 것으로 만든다 */
	private void hide(ReportMedia media) {
		new TransactionTemplate(transactionManager).executeWithoutResult(status -> {
			for (int i = 0; i < MediaDomainService.HIDE_THRESHOLD; i++) {
				mediaRepository.incrementFlagCount(media.getId());
			}
			assertThat(mediaRepository.hideIfFlagged(media.getId(), MediaDomainService.HIDE_THRESHOLD)).isEqualTo(1);
		});
	}

	private static String body(MvcTestResult result) {
		assertThat(result).hasStatusOk();
		return body400(result);
	}

	private static String body400(MvcTestResult result) {
		try {
			return result.getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
		} catch (java.io.UnsupportedEncodingException e) {
			throw new IllegalStateException(e);
		}
	}
}
