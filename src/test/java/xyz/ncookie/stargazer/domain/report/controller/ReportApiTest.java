package xyz.ncookie.stargazer.domain.report.controller;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

import com.jayway.jsonpath.JsonPath;

import xyz.ncookie.stargazer.domain.bookmark.repository.BookmarkRepository;
import xyz.ncookie.stargazer.domain.member.entity.Member;
import xyz.ncookie.stargazer.domain.member.repository.MemberRepository;
import xyz.ncookie.stargazer.domain.report.repository.ObservationReportRepository;
import xyz.ncookie.stargazer.global.security.jwt.JwtTokenProvider;
import xyz.ncookie.stargazer.support.IntegrationTestSupport;

/**
 * 관측 후기 API의 응답을 고정한다.
 *
 * 지금은 한국 시간 2026-11-28 21:00이라 오늘 밤은 11-28이다. 1번은 열린 관측지인 강릉 안반데기, 3번은 체험 시설인
 * 영월 별마로천문대다(data.sql).
 */
class ReportApiTest extends IntegrationTestSupport {

	private static final long ANBANDEGI = 1;
	private static final long BYEOLMARO_OBSERVATORY = 3;
	private static final String PASSWORD = "password1234";

	@Autowired
	private MemberRepository memberRepository;

	@Autowired
	private BookmarkRepository bookmarkRepository;

	@Autowired
	private ObservationReportRepository reportRepository;

	@Autowired
	private JwtTokenProvider jwtTokenProvider;

	@Autowired
	private PasswordEncoder passwordEncoder;

	private Member member;
	private Member stranger;

	@BeforeEach
	void setUp() {
		reportRepository.deleteAllInBatch();
		bookmarkRepository.deleteAllInBatch();
		memberRepository.deleteAllInBatch();
		member = memberRepository.save(Member.local("stargazer@example.com", passwordEncoder.encode(PASSWORD), "별지기"));
		stranger = memberRepository.save(Member.local("stranger@example.com", "password", "지나가는 사람"));

		clock.setTo(Instant.parse("2026-11-28T12:00:00Z"));
	}

	/** 다른 테스트가 회원을 지울 때 후기가 남아 있으면 외래 키에 걸린다 */
	@AfterEach
	void tearDown() {
		reportRepository.deleteAllInBatch();
	}

	@Nested
	@DisplayName("PUT /api/v1/spots/{spotId}/reports/{nightDate}")
	class Save {

		@Test
		@DisplayName("로그인하지 않으면 401이다")
		void requiresLogin() {
			assertThat(mvc.put().uri("/api/v1/spots/1/reports/2026-11-27")
				.contentType(MediaType.APPLICATION_JSON)
				.content("{ \"outcome\": \"CLEAR\" }")
				.exchange()).hasStatus(401);
		}

		@Test
		@DisplayName("남긴 후기를 그대로 돌려준다. 현장 사정은 고른 순서와 상관없이 정해진 순서로 나간다")
		void saves() {
			MvcTestResult result = put(member, ANBANDEGI, "2026-11-27",
				"{ \"outcome\": \"PARTLY\", \"conditions\": [\"ICY_ROAD\", \"STREETLIGHTS\", \"ICY_ROAD\"] }");

			assertThat(result).hasStatusOk().bodyJson().isStrictlyEqualTo("""
				{
				  "success": true,
				  "status": 200,
				  "message": "요청이 성공적으로 처리되었습니다.",
				  "data": {
				    "reportId": %d,
				    "nightDate": "2026-11-27",
				    "createdAt": "2026-11-28T12:00:00Z",
				    "spotId": 1,
				    "spotName": "강릉 안반데기",
				    "memberId": %d,
				    "nickname": "별지기",
				    "moon": "CRESCENT",
				    "outcome": "PARTLY",
				    "conditions": ["STREETLIGHTS", "ICY_ROAD"],
				    "text": null,
				    "media": []
				  }
				}
				""".formatted(idOf(result), member.getId()));
		}

		@Test
		@DisplayName("같은 밤에 다시 남기면 고쳐 쓰고 reportId는 그대로다")
		void rewrites() {
			long first = idOf(put(member, ANBANDEGI, "2026-11-27",
				"{ \"outcome\": \"CLEAR\", \"conditions\": [\"MANY_CARS\"] }"));

			MvcTestResult second = put(member, ANBANDEGI, "2026-11-27", "{ \"outcome\": \"CLOUDED\" }");

			assertThat(second).hasStatusOk().bodyJson().isLenientlyEqualTo("""
				{ "data": { "reportId": %d, "outcome": "CLOUDED", "conditions": [] } }
				""".formatted(first));
			assertThat(reportRepository.count()).isEqualTo(1);
		}

		@Test
		@DisplayName("createdAt은 처음 남긴 시각이고 고쳐 써도 바뀌지 않는다")
		void keepsCreatedAtOnRewrite() {
			put(member, ANBANDEGI, "2026-11-27", "{ \"outcome\": \"CLEAR\" }");
			clock.setTo(Instant.parse("2026-11-28T13:30:00Z"));

			MvcTestResult second = put(member, ANBANDEGI, "2026-11-27", "{ \"outcome\": \"CLOUDED\" }");

			assertThat(second).hasStatusOk().bodyJson().isLenientlyEqualTo("""
				{ "data": { "outcome": "CLOUDED", "createdAt": "2026-11-28T12:00:00Z" } }
				""");
			assertThat(list(member, ANBANDEGI)).hasStatusOk().bodyJson().isLenientlyEqualTo("""
				{ "data": { "mine": [ { "createdAt": "2026-11-28T12:00:00Z" } ] } }
				""");
		}

		@Test
		@DisplayName("같은 밤의 후기가 동시에 여러 번 와도 모두 200이고 한 줄만 남는다")
		void concurrentPuts() throws Exception {
			int requests = 8;
			ExecutorService pool = Executors.newFixedThreadPool(requests);
			CountDownLatch start = new CountDownLatch(1);
			try {
				List<Future<MvcTestResult>> futures = new ArrayList<>();
				for (int i = 0; i < requests; i++) {
					futures.add(pool.submit(() -> {
						start.await();
						return put(member, ANBANDEGI, "2026-11-27", "{ \"outcome\": \"CLEAR\" }");
					}));
				}
				start.countDown();

				Set<Long> ids = new HashSet<>();
				for (Future<MvcTestResult> future : futures) {
					MvcTestResult result = future.get(30, TimeUnit.SECONDS);
					assertThat(result).hasStatusOk();
					ids.add(idOf(result));
				}
				assertThat(ids).hasSize(1);
				assertThat(reportRepository.count()).isEqualTo(1);
			} finally {
				pool.shutdownNow();
			}
		}

		@Test
		@DisplayName("다른 사람이 같은 밤에 남기면 따로 한 줄이 생긴다")
		void othersAreSeparate() {
			long mine = idOf(put(member, ANBANDEGI, "2026-11-27", "{ \"outcome\": \"CLEAR\" }"));
			long theirs = idOf(put(stranger, ANBANDEGI, "2026-11-27", "{ \"outcome\": \"CLOUDED\" }"));

			assertThat(theirs).isNotEqualTo(mine);
			assertThat(reportRepository.count()).isEqualTo(2);
		}

		@Test
		@DisplayName("오늘 밤과 지난 밤은 날짜 제한 없이 남길 수 있다")
		void range() {
			assertThat(put(member, ANBANDEGI, "2026-11-28", "{ \"outcome\": \"CLEAR\" }")).hasStatusOk();
			assertThat(put(member, ANBANDEGI, "2026-11-20", "{ \"outcome\": \"CLEAR\" }")).hasStatusOk();
			assertThat(put(member, ANBANDEGI, "2025-08-12", "{ \"outcome\": \"CLEAR\" }")).hasStatusOk();
		}

		@Test
		@DisplayName("내일 밤은 400이다")
		void future() {
			assertThat(put(member, ANBANDEGI, "2026-11-29", "{ \"outcome\": \"CLEAR\" }"))
				.hasStatus(400).bodyJson().isLenientlyEqualTo("""
					{ "success": false, "status": 400, "message": "아직 오지 않은 밤에는 후기를 남길 수 없습니다." }
					""");
		}

		@Test
		@DisplayName("outcome이 없거나 없는 값이면 400이다")
		void invalidOutcome() {
			assertThat(put(member, ANBANDEGI, "2026-11-27", "{ \"conditions\": [] }")).hasStatus(400);
			assertThat(put(member, ANBANDEGI, "2026-11-27", "{ \"outcome\": \"AMAZING\" }")).hasStatus(400);
			assertThat(put(member, ANBANDEGI, "2026-11-27",
				"{ \"outcome\": \"CLEAR\", \"conditions\": [\"NOISY\"] }")).hasStatus(400);
		}

		@Test
		@DisplayName("날짜 형식이 틀리면 400이다")
		void invalidDate() {
			assertThat(put(member, ANBANDEGI, "yesterday", "{ \"outcome\": \"CLEAR\" }")).hasStatus(400);
		}

		@Test
		@DisplayName("없는 명소는 404다")
		void unknownSpot() {
			assertThat(put(member, 9999, "2026-11-27", "{ \"outcome\": \"CLEAR\" }")).hasStatus(404);
		}

		@Test
		@DisplayName("체험 시설에는 남길 수 없다")
		void facility() {
			assertThat(put(member, BYEOLMARO_OBSERVATORY, "2026-11-27", "{ \"outcome\": \"CLEAR\" }"))
				.hasStatus(400).bodyJson().isLenientlyEqualTo("""
					{ "message": "후기는 열린 관측지에만 남길 수 있습니다." }
					""");
		}
	}

	@Nested
	@DisplayName("DELETE /api/v1/spots/{spotId}/reports/{nightDate}")
	class Delete {

		@Test
		@DisplayName("로그인하지 않으면 401이다")
		void requiresLogin() {
			assertThat(mvc.delete().uri("/api/v1/spots/1/reports/2026-11-27").exchange()).hasStatus(401);
		}

		@Test
		@DisplayName("내 후기를 지운다")
		void deletes() {
			put(member, ANBANDEGI, "2026-11-27", "{ \"outcome\": \"CLEAR\" }");

			assertThat(delete(member, ANBANDEGI, "2026-11-27")).hasStatusOk();
			assertThat(reportRepository.count()).isZero();
		}

		@Test
		@DisplayName("다른 사람은 내 후기를 지울 수 없다. 그 사람이 그 밤에 남긴 후기가 없으니 404다")
		void othersCannotDelete() {
			put(member, ANBANDEGI, "2026-11-27", "{ \"outcome\": \"CLEAR\" }");

			assertThat(delete(stranger, ANBANDEGI, "2026-11-27")).hasStatus(404).bodyJson().isLenientlyEqualTo("""
				{ "message": "그날 밤에 남긴 후기가 없습니다." }
				""");
			assertThat(reportRepository.count()).isEqualTo(1);
		}

		@Test
		@DisplayName("없는 명소는 404다")
		void unknownSpot() {
			assertThat(delete(member, 9999, "2026-11-27")).hasStatus(404);
		}
	}

	@Nested
	@DisplayName("GET /api/v1/spots/{spotId}/reports")
	class Reports {

		@Test
		@DisplayName("후기가 없으면 개수는 모두 0이고 목록은 비어 있다")
		void empty() {
			assertThat(list(null, ANBANDEGI)).hasStatusOk().bodyJson().isStrictlyEqualTo("""
				{
				  "success": true,
				  "status": 200,
				  "message": "요청이 성공적으로 처리되었습니다.",
				  "data": {
				    "spotId": 1,
				    "total": 0,
				    "counts": { "CLEAR": 0, "PARTLY": 0, "CLOUDED": 0, "NO_ACCESS": 0 },
				    "recent": [],
				    "mine": []
				  }
				}
				""");
		}

		@Test
		@DisplayName("로그인하지 않아도 최근 후기를 늦은 밤부터 닉네임과 함께 본다. 내 후기는 비어 있다")
		void anonymous() {
			long older = idOf(put(member, ANBANDEGI, "2026-11-25", "{ \"outcome\": \"NO_ACCESS\", \"conditions\": [\"ICY_ROAD\"] }"));
			long newer = idOf(put(stranger, ANBANDEGI, "2026-11-27", "{ \"outcome\": \"CLEAR\", \"conditions\": [\"STREETLIGHTS\"] }"));
			long mine = idOf(put(member, ANBANDEGI, "2026-11-27", "{ \"outcome\": \"CLEAR\" }"));

			assertThat(list(null, ANBANDEGI)).hasStatusOk().bodyJson().isStrictlyEqualTo("""
				{
				  "success": true,
				  "status": 200,
				  "message": "요청이 성공적으로 처리되었습니다.",
				  "data": {
				    "spotId": 1,
				    "total": 3,
				    "counts": { "CLEAR": 2, "PARTLY": 0, "CLOUDED": 0, "NO_ACCESS": 1 },
				    "recent": [
				      { "reportId": %d, "nightDate": "2026-11-27", "createdAt": "2026-11-28T12:00:00Z", "spotId": 1, "spotName": "강릉 안반데기", "memberId": %d, "nickname": "별지기", "moon": "CRESCENT", "outcome": "CLEAR", "conditions": [], "text": null, "media": [] },
				      { "reportId": %d, "nightDate": "2026-11-27", "createdAt": "2026-11-28T12:00:00Z", "spotId": 1, "spotName": "강릉 안반데기", "memberId": %d, "nickname": "지나가는 사람", "moon": "CRESCENT", "outcome": "CLEAR", "conditions": ["STREETLIGHTS"], "text": null, "media": [] },
				      { "reportId": %d, "nightDate": "2026-11-25", "createdAt": "2026-11-28T12:00:00Z", "spotId": 1, "spotName": "강릉 안반데기", "memberId": %d, "nickname": "별지기", "moon": "CRESCENT", "outcome": "NO_ACCESS", "conditions": ["ICY_ROAD"], "text": null, "media": [] }
				    ],
				    "mine": []
				  }
				}
				""".formatted(mine, member.getId(), newer, stranger.getId(), older, member.getId()));
		}

		@Test
		@DisplayName("로그인하면 내가 이 명소에 남긴 후기가 늦은 밤부터 함께 온다")
		void mine() {
			put(member, ANBANDEGI, "2026-11-25", "{ \"outcome\": \"PARTLY\" }");
			put(member, ANBANDEGI, "2026-11-27", "{ \"outcome\": \"CLEAR\", \"conditions\": [\"MANY_CARS\"] }");
			put(stranger, ANBANDEGI, "2026-11-27", "{ \"outcome\": \"CLOUDED\" }");

			String body = bodyOf(list(member, ANBANDEGI));

			assertThat((List<String>) JsonPath.read(body, "$.data.mine[*].nightDate"))
				.containsExactly("2026-11-27", "2026-11-25");
			assertThat((List<String>) JsonPath.read(body, "$.data.mine[0].conditions"))
				.containsExactly("MANY_CARS");
			assertThat((List<String>) JsonPath.read(body, "$.data.mine[*].nickname"))
				.containsOnly("별지기");
		}

		@Test
		@DisplayName("다른 명소의 후기는 섞이지 않는다")
		void perSpot() {
			put(member, 2, "2026-11-27", "{ \"outcome\": \"CLEAR\" }");

			assertThat(list(null, ANBANDEGI)).hasStatusOk().bodyJson().isLenientlyEqualTo("""
				{ "data": { "total": 0, "recent": [] } }
				""");
		}

		@Test
		@DisplayName("없는 명소는 404, 체험 시설은 400이다")
		void unknownAndFacility() {
			assertThat(list(null, 9999)).hasStatus(404);
			assertThat(list(null, BYEOLMARO_OBSERVATORY)).hasStatus(400);
		}
	}

	@Test
	@DisplayName("탈퇴하면 그 회원의 후기도 지워진다")
	void withdrawalDeletesReports() {
		put(member, ANBANDEGI, "2026-11-27", "{ \"outcome\": \"CLEAR\" }");
		put(stranger, ANBANDEGI, "2026-11-27", "{ \"outcome\": \"CLOUDED\" }");

		assertThat(mvc.delete().uri("/api/v1/members/me")
			.header("Authorization", bearer(member))
			.contentType(MediaType.APPLICATION_JSON)
			.content("{ \"password\": \"" + PASSWORD + "\" }")
			.exchange()).hasStatusOk();

		assertThat(list(null, ANBANDEGI)).hasStatusOk().bodyJson().isLenientlyEqualTo("""
			{ "data": { "total": 1, "recent": [ { "nickname": "지나가는 사람" } ] } }
			""");
	}

	// ---- 준비 ----

	private MvcTestResult put(Member who, long spotId, String night, String body) {
		return mvc.put().uri("/api/v1/spots/" + spotId + "/reports/" + night)
			.header("Authorization", bearer(who))
			.contentType(MediaType.APPLICATION_JSON)
			.content(body)
			.exchange();
	}

	private MvcTestResult delete(Member who, long spotId, String night) {
		return mvc.delete().uri("/api/v1/spots/" + spotId + "/reports/" + night)
			.header("Authorization", bearer(who))
			.exchange();
	}

	private MvcTestResult list(Member who, long spotId) {
		var request = mvc.get().uri("/api/v1/spots/" + spotId + "/reports");
		if (who != null) {
			request = request.header("Authorization", bearer(who));
		}
		return request.exchange();
	}

	private String bearer(Member who) {
		return "Bearer " + jwtTokenProvider.createAccessToken(who.getId());
	}

	private static long idOf(MvcTestResult result) {
		Number id = JsonPath.read(bodyOf(result), "$.data.reportId");
		return id.longValue();
	}

	private static String bodyOf(MvcTestResult result) {
		assertThat(result).hasStatusOk();
		try {
			return result.getResponse().getContentAsString(StandardCharsets.UTF_8);
		} catch (java.io.UnsupportedEncodingException e) {
			throw new IllegalStateException(e);
		}
	}
}
