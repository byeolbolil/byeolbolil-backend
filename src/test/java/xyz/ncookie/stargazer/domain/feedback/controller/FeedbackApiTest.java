package xyz.ncookie.stargazer.domain.feedback.controller;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

import com.jayway.jsonpath.JsonPath;

import xyz.ncookie.stargazer.domain.feedback.entity.Feedback;
import xyz.ncookie.stargazer.domain.feedback.entity.FeedbackCategory;
import xyz.ncookie.stargazer.domain.feedback.entity.MismatchReason;
import xyz.ncookie.stargazer.domain.feedback.model.PlanAnswer;
import xyz.ncookie.stargazer.domain.feedback.model.PlanFeedbackSource;
import xyz.ncookie.stargazer.domain.feedback.repository.FeedbackRepository;
import xyz.ncookie.stargazer.domain.member.entity.Member;
import xyz.ncookie.stargazer.domain.member.entity.Role;
import xyz.ncookie.stargazer.domain.member.repository.MemberRepository;
import xyz.ncookie.stargazer.global.security.jwt.JwtTokenProvider;
import xyz.ncookie.stargazer.support.IntegrationTestSupport;

class FeedbackApiTest extends IntegrationTestSupport {

	/** 한국 시간 2026-12-20 12:00 */
	private static final Instant NOON = Instant.parse("2026-12-20T03:00:00Z");

	@Autowired
	private FeedbackRepository feedbackRepository;

	@Autowired
	private MemberRepository memberRepository;

	@Autowired
	private JwtTokenProvider jwtTokenProvider;

	@BeforeEach
	void setUp() {
		feedbackRepository.deleteAllInBatch();
		clock.setTo(NOON);
	}

	@AfterEach
	void tearDown() {
		feedbackRepository.deleteAllInBatch();
	}

	@Nested
	@DisplayName("POST /api/v1/feedback")
	class Submit {

		@Test
		@DisplayName("로그인하지 않아도 201과 번호를 주고, 회원과 주소 없이 앞뒤 공백을 걷어 저장한다")
		void anonymous() {
			MvcTestResult result = submit("10.0.0.1",
				"{ \"category\": \"FORECAST\", \"comment\": \"  구름 지도가 실제보다 맑게 보였어요. \", \"path\": \"/s/1/2026-12-20\" }");

			assertThat(result).hasStatus(201);
			assertThat(result).bodyJson().extractingPath("$.data").isEqualTo(
				Map.of("id", feedbackRepository.findAll().get(0).getId().intValue()));
			assertThat(feedbackRepository.findAll()).singleElement().satisfies(saved -> {
				assertThat(saved.getCategory()).isEqualTo(FeedbackCategory.FORECAST);
				assertThat(saved.getComment()).isEqualTo("구름 지도가 실제보다 맑게 보였어요.");
				assertThat(saved.getPath()).isEqualTo("/s/1/2026-12-20");
				assertThat(saved.getPlanId()).isNull();
				assertThat(saved.getCreatedAt()).isEqualTo(NOON);
			});
		}

		@Test
		@DisplayName("갈래가 없거나 모르는 값이면, 의견이 비었거나 1000자를 넘으면 400이다")
		void invalid() {
			assertThat(submit("10.0.0.2", "{ \"comment\": \"좋아요\" }")).hasStatus(400);
			assertThat(submit("10.0.0.2", "{ \"category\": \"WEATHER\", \"comment\": \"좋아요\" }")).hasStatus(400);
			assertThat(submit("10.0.0.2", "{ \"category\": \"APP\", \"comment\": \"   \" }")).hasStatus(400);
			assertThat(submit("10.0.0.2", "{ \"category\": \"APP\", \"comment\": \"" + "가".repeat(1001) + "\" }"))
				.hasStatus(400);
			assertThat(submit("10.0.0.2", "{ \"category\": \"APP\", \"comment\": \"" + "가".repeat(1000) + "\" }"))
				.hasStatus(201);
		}

		@Test
		@DisplayName("한 주소에서 한 시간에 5건까지 받고 여섯 번째는 429다. 다른 주소는 그대로 받는다")
		void rateLimited() {
			for (int i = 0; i < 5; i++) {
				assertThat(submit("10.0.0.3", "{ \"category\": \"IDEA\", \"comment\": \"" + i + "\" }")).hasStatus(201);
			}

			assertThat(submit("10.0.0.3", "{ \"category\": \"IDEA\", \"comment\": \"6\" }")).hasStatus(429)
				.bodyJson().extractingPath("$.message").isEqualTo("의견을 너무 자주 보냈어요. 잠시 뒤에 다시 시도해 주세요.");
			assertThat(submit("10.0.0.4", "{ \"category\": \"IDEA\", \"comment\": \"다른 사람\" }")).hasStatus(201);
			assertThat(feedbackRepository.count()).isEqualTo(6);
		}
	}

	@Nested
	@DisplayName("GET /api/v1/admin/feedback")
	class AdminList {

		private Member admin;
		private Member member;

		@BeforeEach
		void setUpMembers() {
			admin = memberRepository.save(Member.builder()
				.email("feedback-admin@example.com").password("password").nickname("의견관리자").role(Role.ADMIN).build());
			member = memberRepository.save(Member.local("feedback-member@example.com", "password", "의견읽는별"));
		}

		@AfterEach
		void tearDownMembers() {
			memberRepository.deleteAllById(List.of(admin.getId(), member.getId()));
		}

		@Test
		@DisplayName("로그인하지 않으면 401, 관리자가 아니면 403이다")
		void adminOnly() {
			assertThat(mvc.get().uri("/api/v1/admin/feedback").exchange()).hasStatus(401);
			assertThat(list(member, "")).hasStatus(403);
		}

		@Test
		@DisplayName("새것부터 주고, 계획 피드백에는 그때의 밤을 원래 모양 그대로 붙인다")
		void newestFirst() throws Exception {
			feedbackRepository.save(Feedback.general(FeedbackCategory.SPOT, "주차장이 닫혀 있었어요.", null,
				NOON.minusSeconds(3600)));
			feedbackRepository.save(Feedback.ofPlan(
				new PlanFeedbackSource(7L, "SPOT", 1L, "강릉 안반데기", 37.6, 128.7, LocalDate.of(2026, 12, 19),
					"DAY_OF", "GOOD", "{\"date\":\"2026-12-19\",\"level\":\"GOOD\"}", NOON.minusSeconds(80000)),
				new PlanAnswer(true, false, List.of(MismatchReason.CLOUD, MismatchReason.NEARBY_LIGHT), null, "마을 불빛이 밝았어요."),
				NOON));

			MvcTestResult result = list(admin, "");

			assertThat(result).hasStatusOk();
			assertThat(result).bodyJson().extractingPath("$.data.page").isEqualTo(0);
			assertThat(result).bodyJson().extractingPath("$.data.size").isEqualTo(20);
			assertThat(result).bodyJson().extractingPath("$.data.hasNext").isEqualTo(false);
			String body = result.getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
			assertThat((List<String>) JsonPath.read(body, "$.data.items[*].type")).containsExactly("PLAN", "GENERAL");
			assertThat((Integer) JsonPath.read(body, "$.data.items[0].planId")).isEqualTo(7);
			assertThat((String) JsonPath.read(body, "$.data.items[0].date")).isEqualTo("2026-12-19");
			assertThat((String) JsonPath.read(body, "$.data.items[0].place.name")).isEqualTo("강릉 안반데기");
			assertThat((List<String>) JsonPath.read(body, "$.data.items[0].reasons")).containsExactly("CLOUD", "NEARBY_LIGHT");
			assertThat((String) JsonPath.read(body, "$.data.items[0].createdAt")).isEqualTo("2026-12-20T12:00:00+09:00");
			assertThat((String) JsonPath.read(body, "$.data.items[0].snapshot.kind")).isEqualTo("DAY_OF");
			assertThat((String) JsonPath.read(body, "$.data.items[0].snapshot.night.level")).isEqualTo("GOOD");
			assertThat((String) JsonPath.read(body, "$.data.items[1].category")).isEqualTo("SPOT");
			assertThat((Map<String, Object>) JsonPath.read(body, "$.data.items[1]"))
				.doesNotContainKeys("planId", "snapshot", "place", "went", "memberId");
		}

		@Test
		@DisplayName("page와 size로 나눠 읽고, 범위 밖이면 400이다")
		void paging() {
			for (int i = 0; i < 3; i++) {
				feedbackRepository.save(Feedback.general(FeedbackCategory.APP, "의견 " + i, null, NOON.plusSeconds(i)));
			}

			assertThat(list(admin, "?page=0&size=2")).hasStatusOk().bodyJson().extractingPath("$.data.hasNext")
				.isEqualTo(true);
			assertThat(list(admin, "?page=1&size=2")).hasStatusOk().bodyJson().extractingPath("$.data.items[*].comment")
				.isEqualTo(List.of("의견 0"));
			assertThat(list(admin, "?size=0")).hasStatus(400);
			assertThat(list(admin, "?size=101")).hasStatus(400);
			assertThat(list(admin, "?page=-1")).hasStatus(400);
		}

		private MvcTestResult list(Member who, String query) {
			return mvc.get().uri("/api/v1/admin/feedback" + query)
				.header("Authorization", "Bearer " + jwtTokenProvider.createAccessToken(who.getId())).exchange();
		}
	}

	/** 테스트의 연결은 127.0.0.1이라 X-Forwarded-For의 맨 끝 값이 보낸 쪽의 주소가 된다 */
	private MvcTestResult submit(String address, String json) {
		return mvc.post().uri("/api/v1/feedback").header("X-Forwarded-For", address)
			.contentType(MediaType.APPLICATION_JSON).content(json).exchange();
	}
}
