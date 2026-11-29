package xyz.ncookie.stargazer.domain.report.controller;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.time.LocalDate;
import java.util.EnumSet;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

import xyz.ncookie.stargazer.domain.bookmark.repository.BookmarkRepository;
import xyz.ncookie.stargazer.domain.media.entity.MediaKind;
import xyz.ncookie.stargazer.domain.media.entity.ReportMedia;
import xyz.ncookie.stargazer.domain.media.repository.ReportMediaFlagRepository;
import xyz.ncookie.stargazer.domain.media.repository.ReportMediaRepository;
import xyz.ncookie.stargazer.domain.member.entity.Member;
import xyz.ncookie.stargazer.domain.member.repository.MemberRepository;
import xyz.ncookie.stargazer.domain.report.entity.ObservationReport;
import xyz.ncookie.stargazer.domain.report.entity.ReportCondition;
import xyz.ncookie.stargazer.domain.report.entity.ReportOutcome;
import xyz.ncookie.stargazer.domain.report.repository.ObservationReportRepository;
import xyz.ncookie.stargazer.domain.spot.entity.ObservationSpot;
import xyz.ncookie.stargazer.domain.spot.repository.ObservationRepository;
import xyz.ncookie.stargazer.support.IntegrationTestSupport;

/**
 * 공개 프로필과 후기에 실리는 달 단계. 지금은 한국 시간 2026-11-28 21:00이다.
 * 다녀온 밤은 같은 밤에 여러 곳을 남겨도 한 밤이고, 7일이 지난 후기도 센다.
 */
class MemberProfileApiTest extends IntegrationTestSupport {

	private static final Instant NOW = Instant.parse("2026-11-28T12:00:00Z");

	@Autowired
	private MemberRepository memberRepository;

	@Autowired
	private BookmarkRepository bookmarkRepository;

	@Autowired
	private ObservationReportRepository reportRepository;

	@Autowired
	private ReportMediaRepository mediaRepository;

	@Autowired
	private ReportMediaFlagRepository flagRepository;

	@Autowired
	private ObservationRepository spotRepository;

	@Autowired
	private PlatformTransactionManager transactionManager;

	private Member walker;
	private Member newcomer;
	private ObservationSpot anbandegi;
	private ObservationSpot second;

	@BeforeEach
	void setUp() {
		clearTables();
		walker = memberRepository.save(Member.local("walker@example.com", "password", "별지기"));
		newcomer = memberRepository.save(Member.local("newcomer@example.com", "password", "새내기"));
		anbandegi = spotRepository.findById(1L).orElseThrow();
		second = spotRepository.findById(2L).orElseThrow();
		clock.setTo(NOW);
	}

	@AfterEach
	void tearDown() {
		clearTables();
	}

	private void clearTables() {
		flagRepository.deleteAllInBatch();
		mediaRepository.deleteAllInBatch();
		reportRepository.deleteAllInBatch();
		bookmarkRepository.deleteAllInBatch();
		memberRepository.deleteAllInBatch();
	}

	@Test
	@DisplayName("후기를 남긴 적 없는 회원은 닉네임이 새지 않도록 프로필이 없다")
	void memberWithoutReportsHasNoProfile() {
		assertThat(profile(newcomer.getId(), "")).hasStatus(404);
	}

	@Test
	@DisplayName("같은 밤에 두 곳에 남겨도 한 밤이고, 7일 지난 후기도 센다")
	void countsDistinctNights() {
		report(walker, anbandegi, "2026-11-28");
		report(walker, second, "2026-11-28");
		report(walker, anbandegi, "2026-10-01");

		assertThat(profile(walker.getId(), "")).hasStatusOk().bodyJson().isLenientlyEqualTo("""
			{ "data": { "nights": 2, "moon": "CRESCENT" } }
			""");
	}

	@Test
	@DisplayName("다섯 밤이 되면 반달이 된다")
	void halfMoon() {
		for (int day = 1; day <= 5; day++) {
			report(walker, anbandegi, "2026-11-0" + day);
		}

		assertThat(profile(walker.getId(), "")).bodyJson().isLenientlyEqualTo("""
			{ "data": { "nights": 5, "moon": "HALF" } }
			""");
	}

	@Test
	@DisplayName("사진 수는 완료되고 가려지지 않은 사진만 센다")
	void countsVisiblePhotos() {
		ObservationReport r = report(walker, anbandegi, "2026-11-28");
		photo(r, MediaKind.PHOTO, true, false);
		photo(r, MediaKind.PHOTO, true, false);
		photo(r, MediaKind.PHOTO, false, false);
		photo(r, MediaKind.VIDEO, true, false);
		photo(r, MediaKind.PHOTO, true, true);

		assertThat(profile(walker.getId(), "")).bodyJson().isLenientlyEqualTo("""
			{ "data": { "photos": 2 } }
			""");
	}

	@Test
	@DisplayName("후기는 늦은 밤부터 쪽으로 나뉘고 명소와 달이 붙는다")
	void pagesReports() {
		report(walker, anbandegi, "2026-11-26");
		report(walker, second, "2026-11-28");
		report(walker, anbandegi, "2026-11-27");
		report(newcomer, anbandegi, "2026-11-28");

		assertThat(profile(walker.getId(), "?size=2")).bodyJson().isLenientlyEqualTo("""
			{ "data": { "page": 0, "size": 2, "hasNext": true, "reports": [
			  { "nightDate": "2026-11-28", "spotId": 2, "memberId": %d, "nickname": "별지기", "moon": "CRESCENT" },
			  { "nightDate": "2026-11-27", "spotId": 1, "moon": "CRESCENT" }
			] } }
			""".formatted(walker.getId()));
		assertThat(profile(walker.getId(), "?size=2&page=1")).bodyJson().isLenientlyEqualTo("""
			{ "data": { "page": 1, "hasNext": false, "reports": [ { "nightDate": "2026-11-26" } ] } }
			""");
	}

	@Test
	@DisplayName("쪽 크기는 50으로 막고, 잘못된 쪽 번호와 크기는 고쳐 읽는다")
	void clampsPaging() {
		report(walker, anbandegi, "2026-11-28");
		assertThat(profile(walker.getId(), "?size=500")).bodyJson().isLenientlyEqualTo("""
			{ "data": { "size": 50 } }
			""");
		assertThat(profile(walker.getId(), "?size=0&page=-4")).bodyJson().isLenientlyEqualTo("""
			{ "data": { "size": 20, "page": 0 } }
			""");
		assertThat(profile(walker.getId(), "?size=50&page=2147483647")).hasStatusOk().bodyJson().isLenientlyEqualTo("""
			{ "data": { "hasNext": false, "reports": [] } }
			""");
	}

	@Test
	@DisplayName("명소의 후기 목록에는 작성자마다 회원 번호와 달 단계가 실린다")
	void spotReportsCarryMoon() {
		report(walker, anbandegi, "2026-11-28");
		report(walker, second, "2026-11-27");
		report(walker, second, "2026-11-26");
		report(walker, second, "2026-11-25");
		report(walker, second, "2026-11-24");
		report(newcomer, anbandegi, "2026-11-27");

		assertThat(mvc.get().uri("/api/v1/spots/1/reports").exchange()).hasStatusOk().bodyJson().isLenientlyEqualTo("""
			{ "data": { "recent": [
			  { "memberId": %d, "nickname": "별지기", "moon": "HALF" },
			  { "memberId": %d, "nickname": "새내기", "moon": "CRESCENT" }
			] } }
			""".formatted(walker.getId(), newcomer.getId()));
	}

	@Test
	@DisplayName("좌표 후기도 프로필에 오고, 명소가 없으니 spotId와 spotName이 null이다")
	void placeReportInProfile() {
		reportRepository.save(ObservationReport.at(walker, 37.505, 128.505, false, "강릉시 왕산면",
			LocalDate.parse("2026-11-28"), ReportOutcome.CLEAR, EnumSet.noneOf(ReportCondition.class), null, NOW));

		assertThat(profile(walker.getId(), "")).hasStatusOk().bodyJson().isLenientlyEqualTo("""
			{ "data": { "nights": 1, "reports": [ { "nightDate": "2026-11-28", "spotId": null, "spotName": null,
			  "memberId": %d, "moon": "CRESCENT" } ] } }
			""".formatted(walker.getId()));
	}

	@Test
	@DisplayName("없는 회원은 404다")
	void unknownMember() {
		assertThat(profile(999999L, "")).hasStatus(404);
	}

	private MvcTestResult profile(long memberId, String query) {
		return mvc.get().uri("/api/v1/members/" + memberId + "/profile" + query).exchange();
	}

	private ObservationReport report(Member who, ObservationSpot spot, String night) {
		return reportRepository.save(new ObservationReport(who, spot, LocalDate.parse(night), ReportOutcome.CLEAR,
			EnumSet.noneOf(ReportCondition.class), null, NOW));
	}

	private void photo(ObservationReport report, MediaKind kind, boolean ready, boolean hidden) {
		ReportMedia media = new ReportMedia(report, report.getMember(), kind, "k" + System.nanoTime(), "t", "image/jpeg",
			1, 1, 10, 10, null, ReportMedia.ShotInfo.EMPTY, ReportMedia.GearSnapshot.NONE, NOW);
		if (ready) {
			media.complete(NOW);
		}
		media = mediaRepository.save(media);
		if (hidden) {
			long id = media.getId();
			new TransactionTemplate(transactionManager).executeWithoutResult(status -> {
				mediaRepository.incrementFlagCount(id);
				mediaRepository.hideIfFlagged(id, 1);
			});
		}
	}
}
