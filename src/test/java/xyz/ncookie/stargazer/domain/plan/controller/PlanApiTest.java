package xyz.ncookie.stargazer.domain.plan.controller;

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
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

import com.jayway.jsonpath.JsonPath;

import xyz.ncookie.stargazer.domain.feedback.entity.Feedback;
import xyz.ncookie.stargazer.domain.feedback.repository.FeedbackRepository;
import xyz.ncookie.stargazer.domain.member.entity.Member;
import xyz.ncookie.stargazer.domain.member.repository.MemberRepository;
import xyz.ncookie.stargazer.domain.plan.entity.NightPlan;
import xyz.ncookie.stargazer.domain.plan.entity.PlanSnapshot;
import xyz.ncookie.stargazer.domain.plan.entity.PlanSnapshotKind;
import xyz.ncookie.stargazer.domain.plan.entity.PlanStatus;
import xyz.ncookie.stargazer.domain.plan.repository.NightPlanRepository;
import xyz.ncookie.stargazer.domain.plan.repository.PlanSnapshotRepository;
import xyz.ncookie.stargazer.domain.spot.entity.ObservationSpot;
import xyz.ncookie.stargazer.domain.spot.repository.ObservationRepository;
import xyz.ncookie.stargazer.global.security.jwt.JwtTokenProvider;
import xyz.ncookie.stargazer.support.IntegrationTestSupport;
import xyz.ncookie.stargazer.support.OpenMeteoNight;

/**
 * 밤 계획 API의 응답을 고정한다. 예보는 고정한 구름으로 주고, 2026-11-09는 삭이라 달이 등급을 낮추지 않는다
 * (NightAlertRunTest와 같은 밤). 1번은 강릉 안반데기다(data.sql).
 */
class PlanApiTest extends IntegrationTestSupport {

	private static final LocalDate TONIGHT = LocalDate.of(2026, 11, 9);
	private static final LocalDate TOMORROW = TONIGHT.plusDays(1);
	/** 한국 시간 2026-11-09 12:00 */
	private static final Instant NOON = Instant.parse("2026-11-09T03:00:00Z");
	/** 한국 시간 2026-11-10 19:00. 내일 밤 계획의 피드백을 받기 시작한 뒤다 */
	private static final Instant TOMORROW_EVENING = Instant.parse("2026-11-10T10:00:00Z");
	private static final String PASSWORD = "starry-night1!";

	@Autowired
	private MemberRepository memberRepository;

	@Autowired
	private NightPlanRepository nightPlanRepository;

	@Autowired
	private PlanSnapshotRepository planSnapshotRepository;

	@Autowired
	private FeedbackRepository feedbackRepository;

	@Autowired
	private ObservationRepository observationRepository;

	@Autowired
	private JwtTokenProvider jwtTokenProvider;

	@Autowired
	private PasswordEncoder passwordEncoder;

	private Member member;
	private Member stranger;

	@BeforeEach
	void setUp() {
		clearPlans();
		memberRepository.deleteAllInBatch();
		member = memberRepository.save(Member.local("plan@example.com", passwordEncoder.encode(PASSWORD), "별지기"));
		stranger = memberRepository.save(Member.local("stranger@example.com", "password", "지나가는 사람"));
		clock.setTo(NOON);
	}

	/** 다른 테스트가 회원을 지울 때 계획이 남아 있으면 외래 키에 걸린다 */
	@AfterEach
	void tearDown() {
		clearPlans();
	}

	@Nested
	@DisplayName("POST /api/v1/plans")
	class Create {

		@Test
		@DisplayName("로그인하지 않으면 401이다")
		void requiresLogin() {
			assertThat(mvc.post().uri("/api/v1/plans").contentType(MediaType.APPLICATION_JSON)
				.content("{\"date\":\"2026-11-10\",\"spotId\":1}").exchange()).hasStatus(401);
		}

		@Test
		@DisplayName("명소로 만들면 201과 그 밤의 평가를 주고, 그 평가를 알려 준 것으로 적고 CREATED로 남긴다")
		void spot() {
			forecast(OpenMeteoNight.nights(TONIGHT, 90, 0, 90));

			String body = bodyOf(create(member, "{\"date\":\"2026-11-10\",\"spotId\":1}"), 201);

			assertThat((Integer) JsonPath.read(body, "$.status")).isEqualTo(201);
			assertThat((String) JsonPath.read(body, "$.data.date")).isEqualTo("2026-11-10");
			assertThat((String) JsonPath.read(body, "$.data.status")).isEqualTo("PLANNED");
			Map<String, Object> place = JsonPath.read(body, "$.data.place");
			assertThat(place).containsAllEntriesOf(
				Map.of("type", "SPOT", "spotId", 1, "name", "강릉 안반데기",
					"latitude", spotById(1L).getLatitude(), "longitude", spotById(1L).getLongitude()));
			// 하늘 값은 /week?spotId의 장소와 같다. 명소라 지형 너머의 불빛까지 skyGrade에 들어간다
			assertThat(place).containsOnlyKeys("type", "spotId", "name", "latitude", "longitude",
				"skyBrightness", "skyClass", "skyRank", "skyGrade");
			assertThat(skyOf(place)).isEqualTo(skyOf(weekPlace("spotId=1")));
			assertThat((String) JsonPath.read(body, "$.data.night.date")).isEqualTo("2026-11-10");
			assertThat((String) JsonPath.read(body, "$.data.night.level")).isEqualTo("STRONG");
			assertThat((List<?>) JsonPath.read(body, "$.data.night.hours")).isNotEmpty();
			assertThat((String) JsonPath.read(body, "$.data.lastToldLevel")).isEqualTo("STRONG");
			assertThat(body).doesNotContain("\"origin\"", "\"travelMinutes\"", "\"closed\"", "\"alternatives\"");

			NightPlan plan = nightPlanRepository.findAll().get(0);
			List<PlanSnapshot> snapshots = planSnapshotRepository.findAllByPlan_IdOrderByIdAsc(plan.getId());
			assertThat(snapshots).extracting(PlanSnapshot::getKind).containsExactly(PlanSnapshotKind.CREATED);
			assertThat(snapshots.get(0).getNightJson()).contains("\"level\":\"STRONG\"", "\"hours\"");
		}

		@Test
		@DisplayName("좌표와 출발지로 만들면 이동 시간과 떠날 시각을 준다")
		void pointWithOrigin() {
			forecast(OpenMeteoNight.nights(TONIGHT, 90, 0, 90));

			String body = bodyOf(create(member, """
				{ "date": "2026-11-10", "latitude": 37.63, "longitude": 128.74, "name": "안반데기 아래 공터",
				  "origin": { "latitude": 37.5665, "longitude": 126.978, "name": "서울" } }
				"""), 201);

			assertThat((String) JsonPath.read(body, "$.data.place.type")).isEqualTo("POINT");
			assertThat(body).doesNotContain("\"spotId\"");
			assertThat(skyOf(JsonPath.read(body, "$.data.place"))).isEqualTo(skyOf(weekPlace("lat=37.63&lon=128.74")))
				.containsKeys("skyBrightness", "skyClass", "skyRank", "skyGrade");
			assertThat((String) JsonPath.read(body, "$.data.origin.name")).isEqualTo("서울");
			assertThat((Integer) JsonPath.read(body, "$.data.travelMinutes")).isPositive();
			assertThat((String) JsonPath.read(body, "$.data.departAt")).matches("\\d{2}:\\d{2}");
		}

		@Test
		@DisplayName("예보를 받지 못해도 만들고, 밤과 알려 준 등급 없이 돌려준다. 하늘 값은 예보와 상관없어 그대로 있다")
		void withoutForecast() {
			externalApi.openMeteoModelMetaFails();
			externalApi.openMeteoForecastFails();
			externalApi.metNorwayFails();

			String body = bodyOf(create(member, "{\"date\":\"2026-11-10\",\"spotId\":1}"), 201);

			assertThat(body).doesNotContain("\"night\"", "\"lastToldLevel\"");
			assertThat(skyOf(JsonPath.read(body, "$.data.place")))
				.containsKeys("skyBrightness", "skyClass", "skyRank", "skyGrade");
			assertThat(nightPlanRepository.findAll().get(0).getLastToldLevel()).isNull();
		}

		@Test
		@DisplayName("장소를 두 가지로 보내거나, 하나도 다 보내지 않으면 400이다")
		void placeForms() {
			assertThat(create(member, "{\"date\":\"2026-11-10\",\"spotId\":1,\"latitude\":37.6,\"longitude\":128.7}"))
				.hasStatus(400).bodyJson().extractingPath("$.message")
				.isEqualTo("명소 ID나 위도, 경도, 이름 가운데 한 가지로 장소를 정해 주세요.");
			assertThat(create(member, "{\"date\":\"2026-11-10\"}")).hasStatus(400);
			assertThat(create(member, "{\"date\":\"2026-11-10\",\"latitude\":37.6,\"longitude\":128.7}")).hasStatus(400);
		}

		@Test
		@DisplayName("오늘 밤부터 7일 밖의 밤이면 400이다")
		void dateRange() {
			assertThat(create(member, "{\"date\":\"2026-11-16\",\"spotId\":1}")).hasStatus(400).bodyJson()
				.extractingPath("$.message").isEqualTo("오늘 밤부터 7일 안의 밤만 정할 수 있어요.");
			assertThat(create(member, "{\"date\":\"2026-11-08\",\"spotId\":1}")).hasStatus(400);
			assertThat(create(member, "{\"spotId\":1}")).hasStatus(400);
			assertThat(create(member, "{\"date\":\"11월 10일\",\"spotId\":1}")).hasStatus(400);
		}

		@Test
		@DisplayName("없는 명소는 404, 지원 범위 밖의 좌표는 400이다")
		void unknownPlace() {
			assertThat(create(member, "{\"date\":\"2026-11-10\",\"spotId\":999999}")).hasStatus(404);
			assertThat(create(member, "{\"date\":\"2026-11-10\",\"latitude\":48.85,\"longitude\":2.35,\"name\":\"파리\"}"))
				.hasStatus(400).bodyJson().extractingPath("$.message").isEqualTo("지금은 한국 안의 위치만 볼 수 있어요.");
		}

		@Test
		@DisplayName("같은 밤에 계획이 있으면 409이고, 취소한 뒤에는 다시 만들 수 있다")
		void onePerNight() {
			forecast(OpenMeteoNight.nights(TONIGHT, 90, 0, 90));
			Long id = idOf(create(member, "{\"date\":\"2026-11-10\",\"spotId\":1}"));

			assertThat(create(member, "{\"date\":\"2026-11-10\",\"latitude\":37.63,\"longitude\":128.74,\"name\":\"공터\"}"))
				.hasStatus(409).bodyJson().extractingPath("$.message").isEqualTo("이날 밤에는 이미 계획이 있어요.");
			assertThat(create(stranger, "{\"date\":\"2026-11-10\",\"spotId\":1}")).hasStatus(201);

			assertThat(mvc.delete().uri("/api/v1/plans/" + id).header("Authorization", bearer(member)).exchange())
				.hasStatusOk();
			assertThat(create(member, "{\"date\":\"2026-11-10\",\"spotId\":1}")).hasStatus(201);
		}
	}

	@Nested
	@DisplayName("GET /api/v1/plans")
	class List_ {

		@Test
		@DisplayName("다가오는 계획은 평가와 함께 날짜순으로, 지난 7일의 계획은 피드백을 기다리는 것만 준다")
		void upcomingAndFeedbackDue() {
			forecast(OpenMeteoNight.nights(LocalDate.of(2026, 11, 7), 90, 90, 90, 0, 90));
			clock.setTo(Instant.parse("2026-11-07T03:00:00Z"));
			Long past = idOf(create(member, "{\"date\":\"2026-11-07\",\"spotId\":1}"));
			Long skipped = idOf(create(member, "{\"date\":\"2026-11-08\",\"spotId\":1}"));
			Long later = idOf(create(member, "{\"date\":\"2026-11-11\",\"spotId\":1}"));
			clock.setTo(NOON);
			Long tomorrow = idOf(create(member, "{\"date\":\"2026-11-10\",\"spotId\":1}"));
			skip(member, skipped);

			String body = bodyOf(mvc.get().uri("/api/v1/plans").header("Authorization", bearer(member)).exchange(), 200);

			assertThat((List<Integer>) JsonPath.read(body, "$.data.plans[*].id"))
				.containsExactly(tomorrow.intValue(), later.intValue());
			assertThat((List<String>) JsonPath.read(body, "$.data.plans[*].status")).containsOnly("PLANNED");
			assertThat((String) JsonPath.read(body, "$.data.plans[0].night.level")).isEqualTo("STRONG");
			assertThat((List<Integer>) JsonPath.read(body, "$.data.feedbackDue[*].id")).containsExactly(past.intValue());
			assertThat((String) JsonPath.read(body, "$.data.feedbackDue[0].status")).isEqualTo("PAST");
			assertThat((Map<String, Object>) JsonPath.read(body, "$.data.feedbackDue[0]")).doesNotContainKey("night");
			// 지난 밤에도 하늘 값은 예보 없이 구해 싣는다
			assertThat(skyOf(JsonPath.read(body, "$.data.feedbackDue[0].place")))
				.isEqualTo(skyOf(JsonPath.read(body, "$.data.plans[0].place")))
				.containsKeys("skyBrightness", "skyClass", "skyRank", "skyGrade");
		}

		@Test
		@DisplayName("로그인하지 않으면 401, 계획이 없으면 빈 배열 둘이다")
		void empty() {
			assertThat(mvc.get().uri("/api/v1/plans").exchange()).hasStatus(401);
			assertThat(mvc.get().uri("/api/v1/plans").header("Authorization", bearer(member)).exchange())
				.hasStatusOk().bodyJson().extractingPath("$.data").isEqualTo(Map.of("plans", List.of(), "feedbackDue", List.of()));
		}
	}

	@Nested
	@DisplayName("GET /api/v1/plans/{id}")
	class Get {

		@Test
		@DisplayName("계획한 곳보다 좋은 밤과 그 밤의 더 좋은 곳을 세 곳까지 준다. 계획한 곳은 대안에서 빠진다")
		void alternatives() {
			ObservationSpot anbandegi = spotById(1L);
			externalApi.openMeteoModelMetaReturns("meta-ecmwf-ifs-20261123.json");
			externalApi.openMeteoForecastReturnsBodyFor(anbandegi.getLatitude(), anbandegi.getLongitude(),
				OpenMeteoNight.nights(TONIGHT, 95, 95, 0));
			externalApi.openMeteoForecastReturnsBodyForOthers(OpenMeteoNight.nights(TONIGHT, 0, 0, 0));
			Long id = idOf(create(member, "{\"date\":\"2026-11-10\",\"spotId\":1}"));

			String body = bodyOf(get(member, id), 200);

			assertThat((String) JsonPath.read(body, "$.data.night.level")).isEqualTo("NO");
			assertThat(skyOf(JsonPath.read(body, "$.data.place"))).isEqualTo(skyOf(weekPlace("spotId=1")));
			assertThat((List<String>) JsonPath.read(body, "$.data.alternatives.nights[*].date"))
				.containsExactly("2026-11-11");
			assertThat((String) JsonPath.read(body, "$.data.alternatives.nights[0].level")).isEqualTo("STRONG");
			List<Integer> spotIds = JsonPath.read(body, "$.data.alternatives.places[*].spotId");
			assertThat(spotIds).hasSize(3).doesNotContain(1);
			assertThat((List<String>) JsonPath.read(body, "$.data.alternatives.places[*].level")).containsOnly("STRONG");
		}

		@Test
		@DisplayName("계획한 밤이 이미 가장 좋으면 대안은 빈 배열 둘이다")
		void topLevelHasNoAlternatives() {
			forecast(OpenMeteoNight.nights(TONIGHT, 0, 0, 0));
			Long id = idOf(create(member, "{\"date\":\"2026-11-10\",\"spotId\":1}"));

			assertThat(get(member, id)).hasStatusOk().bodyJson().extractingPath("$.data.alternatives")
				.isEqualTo(Map.of("nights", List.of(), "places", List.of()));
		}

		@Test
		@DisplayName("다른 사람의 계획은 403, 없거나 취소한 계획은 404다")
		void ownership() {
			forecast(OpenMeteoNight.nights(TONIGHT, 0, 0, 0));
			Long id = idOf(create(member, "{\"date\":\"2026-11-10\",\"spotId\":1}"));

			assertThat(get(stranger, id)).hasStatus(403).bodyJson().extractingPath("$.message")
				.isEqualTo("다른 사람의 계획이에요.");
			assertThat(get(member, 999999L)).hasStatus(404);
			assertThat(mvc.delete().uri("/api/v1/plans/" + id).header("Authorization", bearer(stranger)).exchange())
				.hasStatus(403);
			assertThat(mvc.delete().uri("/api/v1/plans/" + id).header("Authorization", bearer(member)).exchange())
				.hasStatusOk();
			assertThat(get(member, id)).hasStatus(404).bodyJson().extractingPath("$.message").isEqualTo("없는 계획이에요.");
			assertThat(nightPlanRepository.findById(id)).get().extracting(NightPlan::getStatus)
				.isEqualTo(PlanStatus.CANCELLED);
		}
	}

	@Nested
	@DisplayName("PATCH /api/v1/plans/{id}")
	class Update {

		@Test
		@DisplayName("날짜를 바꾸면 그 밤의 평가를 새로 알려 준 것으로 적고 CREATED를 하나 더 남긴다")
		void changeDate() {
			forecast(OpenMeteoNight.nights(TONIGHT, 90, 0, 95));
			Long id = idOf(create(member, "{\"date\":\"2026-11-10\",\"spotId\":1}"));

			String body = bodyOf(patch(member, id, "{\"date\":\"2026-11-11\"}"), 200);

			assertThat((String) JsonPath.read(body, "$.data.date")).isEqualTo("2026-11-11");
			assertThat((String) JsonPath.read(body, "$.data.night.level")).isEqualTo("NO");
			assertThat((String) JsonPath.read(body, "$.data.lastToldLevel")).isEqualTo("NO");
			assertThat(planSnapshotRepository.findAllByPlan_IdOrderByIdAsc(id)).extracting(PlanSnapshot::getKind)
				.containsExactly(PlanSnapshotKind.CREATED, PlanSnapshotKind.CREATED);
		}

		@Test
		@DisplayName("출발지만 바꾸면 알림의 기준은 그대로다")
		void changeOriginOnly() {
			forecast(OpenMeteoNight.nights(TONIGHT, 90, 0, 95));
			Long id = idOf(create(member, "{\"date\":\"2026-11-10\",\"spotId\":1}"));

			String body = bodyOf(patch(member, id,
				"{\"origin\":{\"latitude\":37.5665,\"longitude\":126.978}}"), 200);

			assertThat((Integer) JsonPath.read(body, "$.data.travelMinutes")).isPositive();
			assertThat(planSnapshotRepository.findAllByPlan_IdOrderByIdAsc(id)).hasSize(1);
		}

		@Test
		@DisplayName("장소를 명소에서 좌표로 바꿀 수 있고, 두 가지를 함께 보내면 400이다")
		void changePlace() {
			forecast(OpenMeteoNight.nights(TONIGHT, 90, 0, 95));
			Long id = idOf(create(member, "{\"date\":\"2026-11-10\",\"spotId\":1}"));

			assertThat(patch(member, id, "{\"spotId\":1,\"name\":\"공터\"}")).hasStatus(400);
			String body = bodyOf(patch(member, id, "{\"latitude\":37.63,\"longitude\":128.74,\"name\":\"공터\"}"), 200);

			assertThat((String) JsonPath.read(body, "$.data.place.type")).isEqualTo("POINT");
			assertThat(skyOf(JsonPath.read(body, "$.data.place"))).isEqualTo(skyOf(weekPlace("lat=37.63&lon=128.74")));
		}

		@Test
		@DisplayName("다른 계획이 있는 날짜로 옮기면 409, 다른 사람의 계획은 403이다")
		void conflicts() {
			forecast(OpenMeteoNight.nights(TONIGHT, 90, 0, 95));
			Long first = idOf(create(member, "{\"date\":\"2026-11-10\",\"spotId\":1}"));
			idOf(create(member, "{\"date\":\"2026-11-11\",\"spotId\":1}"));

			assertThat(patch(member, first, "{\"date\":\"2026-11-11\"}")).hasStatus(409);
			assertThat(patch(stranger, first, "{\"date\":\"2026-11-12\"}")).hasStatus(403);
			assertThat(patch(member, first, "{\"date\":\"2026-11-20\"}")).hasStatus(400);
		}
	}

	@Nested
	@DisplayName("POST /api/v1/plans/{id}/feedback")
	class PlanFeedback {

		@Test
		@DisplayName("그 밤 18:00 전에는 400이다")
		void tooEarly() {
			forecast(OpenMeteoNight.nights(TONIGHT, 0, 0));
			Long id = idOf(create(member, "{\"date\":\"2026-11-10\",\"spotId\":1}"));

			assertThat(feedback(member, id, "{\"went\":true,\"matched\":true}")).hasStatus(400).bodyJson()
				.extractingPath("$.message").isEqualTo("그날 밤이 시작된 뒤에 남길 수 있어요.");
		}

		@Test
		@DisplayName("고른 답이 맞지 않으면 400이다")
		void invalidAnswers() {
			Long id = pastPlan();

			assertThat(feedback(member, id, "{\"went\":true}")).hasStatus(400);
			assertThat(feedback(member, id, "{\"went\":true,\"matched\":false}")).hasStatus(400).bodyJson()
				.extractingPath("$.message").isEqualTo("앱과 달랐던 점을 하나 이상 골라 주세요.");
			assertThat(feedback(member, id, "{\"went\":true,\"matched\":true,\"reasons\":[\"CLOUD\"]}")).hasStatus(400);
			assertThat(feedback(member, id, "{\"went\":false}")).hasStatus(400);
			assertThat(feedback(member, id, "{\"went\":false,\"missedReason\":\"SCHEDULE\",\"matched\":true}"))
				.hasStatus(400);
			assertThat(feedback(member, id, "{\"went\":true,\"matched\":false,\"reasons\":[\"RAIN\"]}")).hasStatus(400);
			assertThat(feedback(member, id, "{\"matched\":true}")).hasStatus(400);
			assertThat(feedback(member, id, "{\"went\":false,\"missedReason\":\"SCHEDULE\",\"comment\":\"" + "가".repeat(301)
				+ "\"}")).hasStatus(400);
			assertThat(feedbackRepository.count()).isZero();
		}

		@Test
		@DisplayName("남기면 201이고, 회원을 가리키지 않는 줄에 장소와 밤과 마지막 평가를 옮겨 적는다. 두 번째는 409다")
		void submit() {
			Long id = pastPlan();

			String body = bodyOf(feedback(member, id,
				"{\"went\":true,\"matched\":false,\"reasons\":[\"CLOUD\",\"NEARBY_LIGHT\"],\"comment\":\" 구름이 더 많았어요 \"}"),
				201);

			assertThat((Map<String, Object>) JsonPath.read(body, "$.data.feedback")).containsExactlyInAnyOrderEntriesOf(
				Map.of("went", true, "matched", false, "reasons", List.of("CLOUD", "NEARBY_LIGHT"),
					"comment", "구름이 더 많았어요"));
			Feedback saved = feedbackRepository.findAll().get(0);
			assertThat(saved.getPlanId()).isEqualTo(id);
			assertThat(saved.getPlaceName()).isEqualTo("강릉 안반데기");
			assertThat(saved.getSpotId()).isEqualTo(1L);
			assertThat(saved.getNightDate()).isEqualTo(TOMORROW);
			assertThat(saved.getSnapshotKind()).isEqualTo("CREATED");
			assertThat(saved.getSnapshotLevel()).isEqualTo("STRONG");
			assertThat(saved.getSnapshotJson()).contains("\"date\":\"2026-11-10\"");

			assertThat(feedback(member, id, "{\"went\":false,\"missedReason\":\"FORECAST\"}")).hasStatus(409);
		}

		@Test
		@DisplayName("건너뛰면 피드백 목록에서 빠지고, 다른 사람의 계획에는 남길 수 없다")
		void skipAndOwnership() {
			Long id = pastPlan();

			assertThat(feedback(stranger, id, "{\"went\":false,\"missedReason\":\"SCHEDULE\"}")).hasStatus(403);
			assertThat(mvc.post().uri("/api/v1/plans/" + id + "/feedback/skip")
				.header("Authorization", bearer(member)).exchange()).hasStatusOk();
			assertThat(mvc.get().uri("/api/v1/plans").header("Authorization", bearer(member)).exchange())
				.hasStatusOk().bodyJson().extractingPath("$.data.feedbackDue").isEqualTo(List.of());
		}

		@Test
		@DisplayName("탈퇴하면 계획은 지워지고 피드백은 계획 번호만 비운 채 남는다")
		void anonymousAfterWithdrawal() {
			Long id = pastPlan();
			assertThat(feedback(member, id, "{\"went\":false,\"missedReason\":\"FORECAST\"}")).hasStatus(201);

			assertThat(mvc.delete().uri("/api/v1/members/me").header("Authorization", bearer(member))
				.contentType(MediaType.APPLICATION_JSON).content("{ \"password\": \"" + PASSWORD + "\" }").exchange())
				.hasStatusOk();

			assertThat(nightPlanRepository.findAll()).isEmpty();
			assertThat(planSnapshotRepository.findAll()).isEmpty();
			assertThat(feedbackRepository.findAll()).singleElement().satisfies(left -> {
				assertThat(left.getPlanId()).isNull();
				assertThat(left.getPlaceName()).isEqualTo("강릉 안반데기");
				assertThat(left.getMissedReason()).hasToString("FORECAST");
			});
		}

		/** 내일 밤 계획을 만들고, 그 밤 19:00로 시계를 옮긴다 */
		private Long pastPlan() {
			forecast(OpenMeteoNight.nights(TONIGHT, 0, 0));
			Long id = idOf(create(member, "{\"date\":\"2026-11-10\",\"spotId\":1}"));
			clock.setTo(TOMORROW_EVENING);
			return id;
		}
	}

	private MvcTestResult create(Member who, String json) {
		return mvc.post().uri("/api/v1/plans").header("Authorization", bearer(who))
			.contentType(MediaType.APPLICATION_JSON).content(json).exchange();
	}

	private MvcTestResult get(Member who, Long id) {
		return mvc.get().uri("/api/v1/plans/" + id).header("Authorization", bearer(who)).exchange();
	}

	private MvcTestResult patch(Member who, Long id, String json) {
		return mvc.patch().uri("/api/v1/plans/" + id).header("Authorization", bearer(who))
			.contentType(MediaType.APPLICATION_JSON).content(json).exchange();
	}

	private MvcTestResult feedback(Member who, Long id, String json) {
		return mvc.post().uri("/api/v1/plans/" + id + "/feedback").header("Authorization", bearer(who))
			.contentType(MediaType.APPLICATION_JSON).content(json).exchange();
	}

	private void skip(Member who, Long id) {
		assertThat(mvc.post().uri("/api/v1/plans/" + id + "/feedback/skip").header("Authorization", bearer(who))
			.exchange()).hasStatusOk();
	}

	private Long idOf(MvcTestResult result) {
		return ((Integer) JsonPath.read(bodyOf(result, 201), "$.data.id")).longValue();
	}

	private static String bodyOf(MvcTestResult result, int status) {
		assertThat(result).hasStatus(status);
		try {
			return result.getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
		} catch (java.io.UnsupportedEncodingException e) {
			throw new IllegalStateException(e);
		}
	}

	/** /recommendations/week의 장소 하나 */
	private Map<String, Object> weekPlace(String query) {
		return JsonPath.read(bodyOf(mvc.get().uri("/api/v1/recommendations/week?" + query).exchange(), 200),
			"$.data.places[0]");
	}

	/** 장소 객체에서 하늘 값 넷만 */
	private static Map<String, Object> skyOf(Map<String, Object> place) {
		Map<String, Object> sky = new java.util.LinkedHashMap<>(place);
		sky.keySet().retainAll(java.util.Set.of("skyBrightness", "skyClass", "skyRank", "skyGrade"));
		return sky;
	}

	private ObservationSpot spotById(long id) {
		return observationRepository.findById(id).orElseThrow();
	}

	private void forecast(String body) {
		externalApi.openMeteoModelMetaReturns("meta-ecmwf-ifs-20261123.json");
		externalApi.openMeteoForecastReturnsBodyForOthers(body);
	}

	private String bearer(Member who) {
		return "Bearer " + jwtTokenProvider.createAccessToken(who.getId());
	}

	private void clearPlans() {
		feedbackRepository.deleteAllInBatch();
		planSnapshotRepository.deleteAllInBatch();
		nightPlanRepository.deleteAllInBatch();
	}
}
