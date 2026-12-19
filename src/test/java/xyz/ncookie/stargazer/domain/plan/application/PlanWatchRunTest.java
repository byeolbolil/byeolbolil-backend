package xyz.ncookie.stargazer.domain.plan.application;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mock.http.client.MockClientHttpRequest;

import com.jayway.jsonpath.JsonPath;

import xyz.ncookie.stargazer.domain.alert.application.NightAlertApplicationService;
import xyz.ncookie.stargazer.domain.alert.entity.AlertSetting;
import xyz.ncookie.stargazer.domain.alert.entity.PushSubscription;
import xyz.ncookie.stargazer.domain.alert.model.AlertRun;
import xyz.ncookie.stargazer.domain.alert.repository.AlertSettingRepository;
import xyz.ncookie.stargazer.domain.alert.repository.NightAlertRepository;
import xyz.ncookie.stargazer.domain.alert.repository.PushSubscriptionRepository;
import xyz.ncookie.stargazer.domain.alert.webpush.TestPushDevice;
import xyz.ncookie.stargazer.domain.bookmark.entity.Bookmark;
import xyz.ncookie.stargazer.domain.bookmark.entity.BookmarkType;
import xyz.ncookie.stargazer.domain.bookmark.repository.BookmarkRepository;
import xyz.ncookie.stargazer.domain.feedback.repository.FeedbackRepository;
import xyz.ncookie.stargazer.domain.member.entity.Member;
import xyz.ncookie.stargazer.domain.member.repository.MemberRepository;
import xyz.ncookie.stargazer.domain.plan.application.dto.CreatePlanCommand;
import xyz.ncookie.stargazer.domain.plan.entity.NightPlan;
import xyz.ncookie.stargazer.domain.plan.entity.PlanSnapshot;
import xyz.ncookie.stargazer.domain.plan.entity.PlanSnapshotKind;
import xyz.ncookie.stargazer.domain.plan.model.PlanOrigin;
import xyz.ncookie.stargazer.domain.plan.model.PlanTrigger;
import xyz.ncookie.stargazer.domain.plan.repository.NightPlanRepository;
import xyz.ncookie.stargazer.domain.plan.repository.PlanSnapshotRepository;
import xyz.ncookie.stargazer.domain.recommend.model.RecommendationLevel;
import xyz.ncookie.stargazer.domain.recommend.model.RecommendationPolicy;
import xyz.ncookie.stargazer.domain.spot.repository.ObservationRepository;
import xyz.ncookie.stargazer.support.IntegrationTestSupport;
import xyz.ncookie.stargazer.support.OpenMeteoNight;

/**
 * 고정한 예보와 시각으로 계획 알림을 재현하고, 푸시 서비스로 나간 요청을 풀어 본다.
 * 계획은 2026-11-10 밤의 강릉 안반데기(1번)다. 2026-11-09는 삭이라 달이 등급을 낮추지 않는다.
 */
class PlanWatchRunTest extends IntegrationTestSupport {

	private static final LocalDate TONIGHT = LocalDate.of(2026, 11, 9);
	private static final LocalDate PLAN_NIGHT = TONIGHT.plusDays(1);
	/** 한국 시간 11-09 12:00, 20:00, 23:30 */
	private static final Instant DAY_BEFORE_NOON = Instant.parse("2026-11-09T03:00:00Z");
	private static final Instant EVE_20 = Instant.parse("2026-11-09T11:00:00Z");
	private static final Instant EVE_2330 = Instant.parse("2026-11-09T14:30:00Z");
	/** 한국 시간 11-10 08:00, 13:00, 15:00 */
	private static final Instant MORNING_8 = Instant.parse("2026-11-09T23:00:00Z");
	private static final Instant DAY_13 = Instant.parse("2026-11-10T04:00:00Z");
	private static final Instant DAY_15 = Instant.parse("2026-11-10T06:00:00Z");
	/** 한국 시간 11-11 12:00 */
	private static final Instant NEXT_NOON = Instant.parse("2026-11-11T03:00:00Z");

	private static final TestPushDevice PHONE = new TestPushDevice("https://fcm.googleapis.com/fcm/send/plan-phone");

	@Autowired
	private PlanWatchApplicationService planWatchApplicationService;

	@Autowired
	private PlanApplicationService planApplicationService;

	@Autowired
	private NightAlertApplicationService nightAlertApplicationService;

	@Autowired
	private MemberRepository memberRepository;

	@Autowired
	private NightPlanRepository nightPlanRepository;

	@Autowired
	private PlanSnapshotRepository planSnapshotRepository;

	@Autowired
	private FeedbackRepository feedbackRepository;

	@Autowired
	private PushSubscriptionRepository pushSubscriptionRepository;

	@Autowired
	private AlertSettingRepository alertSettingRepository;

	@Autowired
	private NightAlertRepository nightAlertRepository;

	@Autowired
	private BookmarkRepository bookmarkRepository;

	@Autowired
	private ObservationRepository observationRepository;

	private Member member;

	/** 푸시 서비스가 받은 요청. 예보를 바꿀 때마다 새로 받는다 */
	private List<MockClientHttpRequest> pushes;

	@BeforeEach
	void setUp() {
		clear();
		bookmarkRepository.deleteAllInBatch();
		memberRepository.deleteAllInBatch();
		member = memberRepository.save(Member.local("watch@example.com", "password", "별지기"));
		clock.setTo(DAY_BEFORE_NOON);
	}

	@AfterEach
	void tearDown() {
		clear();
		bookmarkRepository.deleteAllInBatch();
	}

	@Test
	@DisplayName("새 예보로 등급이 나빠지면 한 번 알리고, 같은 곳의 더 좋은 밤을 적는다. 다시 돌아도 같은 알림은 가지 않는다")
	void changeOnce() {
		subscribe();
		Long id = planAt(OpenMeteoNight.nights(TONIGHT, 90, 0, 0));
		freshForecast(OpenMeteoNight.nights(TONIGHT, 90, 95, 0));

		assertThat(planWatchApplicationService.watch(PlanTrigger.FORECAST)).isEqualTo(1);

		String payload = PHONE.read(pushes.get(0));
		assertThat((String) JsonPath.read(payload, "$.kind")).isEqualTo("PLAN_CHANGED");
		assertThat((String) JsonPath.read(payload, "$.title")).isEqualTo("내일 밤 별 보기 어려워요");
		assertThat((String) JsonPath.read(payload, "$.body")).isEqualTo("강릉 안반데기 예보가 나빠졌어요. 모레 밤이 더 좋아요.");
		assertThat((String) JsonPath.read(payload, "$.url")).isEqualTo("/plans/" + id);
		assertThat((String) JsonPath.read(payload, "$.tag")).isEqualTo("plan-" + id);
		assertThat((String) JsonPath.read(payload, "$.date")).isEqualTo("2026-11-10");
		assertThat(pushes.get(0).getHeaders().getFirst("Urgency")).isEqualTo("normal");

		NightPlan plan = nightPlanRepository.findById(id).orElseThrow();
		assertThat(plan.getLastToldLevel()).isEqualTo(RecommendationLevel.NO);
		assertThat(plan.getLastChangeSentAt()).isEqualTo(DAY_BEFORE_NOON);
		assertThat(kinds(id)).containsExactly(PlanSnapshotKind.CREATED, PlanSnapshotKind.PLAN_CHANGED);

		assertThat(planWatchApplicationService.watch(PlanTrigger.FORECAST)).isZero();
		assertThat(pushes).hasSize(1);
	}

	@Test
	@DisplayName("밤 시간의 바뀜은 08:00에 그때의 예보로 한 번 보내고, 그사이 되돌아왔으면 보내지 않는다")
	void quietHours() {
		subscribe();
		Long id = planAt(OpenMeteoNight.nights(TONIGHT, 90, 0, 0));

		clock.setTo(EVE_2330);
		freshForecast(OpenMeteoNight.nights(TONIGHT, 90, 95, 0));
		assertThat(planWatchApplicationService.watch(PlanTrigger.FORECAST)).isZero();
		assertThat(pushes).isEmpty();

		clock.setTo(MORNING_8);
		assertThat(planWatchApplicationService.watch(PlanTrigger.MORNING)).isEqualTo(1);
		assertThat((String) JsonPath.read(PHONE.read(pushes.get(0)), "$.title")).isEqualTo("오늘 밤 별 보기 어려워요");

		// 다른 계획: 밤사이 나빠졌다가 아침에 되돌아오면 아무것도 보내지 않는다
		nightPlanRepository.findById(id).ifPresent(plan -> {
			plan.markTold(RecommendationLevel.STRONG, null, DAY_BEFORE_NOON, false);
			nightPlanRepository.save(plan);
		});
		freshForecast(OpenMeteoNight.nights(TONIGHT, 90, 0, 0));
		assertThat(planWatchApplicationService.watch(PlanTrigger.MORNING)).isZero();
		assertThat(pushes).isEmpty();
	}

	@Test
	@DisplayName("전날 20:00에는 바뀌지 않았어도 예고하고, 당일 15:00에는 확정과 함께 그 밤을 DAY_OF로 남긴다")
	void previewAndConfirm() {
		subscribe();
		Long id = planAt(OpenMeteoNight.nights(TONIGHT, 90, 0, 0));

		clock.setTo(EVE_20);
		assertThat(planWatchApplicationService.watch(PlanTrigger.PREVIEW)).isEqualTo(1);
		String preview = PHONE.read(pushes.get(0));
		assertThat((String) JsonPath.read(preview, "$.kind")).isEqualTo("PLAN_PREVIEW");
		assertThat((String) JsonPath.read(preview, "$.title")).isEqualTo("내일 밤 별 보기 아주 좋아요");
		assertThat((String) JsonPath.read(preview, "$.body")).startsWith("강릉 안반데기에 가기로 한 밤이에요.");
		assertThat(pushes.get(0).getHeaders().getFirst("TTL")).isEqualTo("43200");

		clock.setTo(DAY_15);
		assertThat(planWatchApplicationService.watch(PlanTrigger.CONFIRM)).isEqualTo(1);
		String confirm = PHONE.read(pushes.get(1));
		assertThat((String) JsonPath.read(confirm, "$.kind")).isEqualTo("PLAN_CONFIRM");
		assertThat((String) JsonPath.read(confirm, "$.title")).isEqualTo("오늘 밤 별 보기 아주 좋아요");
		assertThat(pushes.get(1).getHeaders().getFirst("Urgency")).isEqualTo("high");
		assertThat(kinds(id)).containsExactly(PlanSnapshotKind.CREATED, PlanSnapshotKind.PLAN_PREVIEW,
			PlanSnapshotKind.DAY_OF, PlanSnapshotKind.PLAN_CONFIRM);
	}

	@Test
	@DisplayName("바뀜을 알린 지 3시간이 안 됐으면 15:00의 확정은 건너뛴다. 그래도 DAY_OF는 남긴다")
	void confirmSuppressedAfterChange() {
		subscribe();
		Long id = planAt(OpenMeteoNight.nights(TONIGHT, 90, 0, 0));
		clock.setTo(DAY_13);
		freshForecast(OpenMeteoNight.nights(TONIGHT, 90, 95, 0));
		assertThat(planWatchApplicationService.watch(PlanTrigger.FORECAST)).isEqualTo(1);

		clock.setTo(DAY_15);
		assertThat(planWatchApplicationService.watch(PlanTrigger.CONFIRM)).isZero();
		assertThat(pushes).hasSize(1);
		assertThat(kinds(id)).containsExactly(PlanSnapshotKind.CREATED, PlanSnapshotKind.PLAN_CHANGED,
			PlanSnapshotKind.DAY_OF);
	}

	@Test
	@DisplayName("좋은 밤 알림을 켜지 않았어도 계획 알림은 가고, 기기가 없으면 조용히 건너뛰며 알려 준 등급도 그대로다")
	void independentOfAlertSwitch() {
		Long id = planAt(OpenMeteoNight.nights(TONIGHT, 90, 0, 0));
		freshForecast(OpenMeteoNight.nights(TONIGHT, 90, 95, 0));

		assertThat(planWatchApplicationService.watch(PlanTrigger.FORECAST)).isZero();
		assertThat(nightPlanRepository.findById(id).orElseThrow().getLastToldLevel()).isEqualTo(RecommendationLevel.STRONG);

		subscribe();
		assertThat(alertSettingRepository.findByMember_Id(member.getId())).isEmpty();
		assertThat(planWatchApplicationService.watch(PlanTrigger.FORECAST)).isEqualTo(1);
		assertThat(pushes).hasSize(1);
	}

	@Test
	@DisplayName("계획을 만들 때 예보를 받지 못했으면 처음 받은 평가를 알리지 않고 기준으로 삼는다")
	void baselineWithoutPush() {
		subscribe();
		externalApi.openMeteoModelMetaFails();
		externalApi.openMeteoForecastFails();
		externalApi.metNorwayFails();
		Long id = planApplicationService.create(new CreatePlanCommand(member.getId(), PLAN_NIGHT, 1L, null, null, null,
			null)).id();

		freshForecast(OpenMeteoNight.nights(TONIGHT, 90, 0, 0));
		assertThat(planWatchApplicationService.watch(PlanTrigger.FORECAST)).isZero();

		assertThat(pushes).isEmpty();
		assertThat(nightPlanRepository.findById(id).orElseThrow().getLastToldLevel()).isEqualTo(RecommendationLevel.STRONG);
	}

	@Test
	@DisplayName("다음 날 12:00에 피드백을 한 번 묻고, 다시 묻지 않는다. 건너뛴 계획에는 묻지 않는다")
	void feedbackOnce() {
		subscribe();
		Long id = planAt(OpenMeteoNight.nights(TONIGHT, 90, 0, 0));

		clock.setTo(NEXT_NOON);
		assertThat(planWatchApplicationService.askFeedback()).isEqualTo(1);
		String payload = PHONE.read(pushes.get(0));
		assertThat((String) JsonPath.read(payload, "$.kind")).isEqualTo("PLAN_FEEDBACK");
		assertThat((String) JsonPath.read(payload, "$.title")).isEqualTo("어젯밤 별 보기는 어땠어요?");
		assertThat((String) JsonPath.read(payload, "$.url")).isEqualTo("/plans/" + id);

		assertThat(planWatchApplicationService.askFeedback()).isZero();
		assertThat(pushes).hasSize(1);
	}

	@Test
	@DisplayName("건너뛴 계획에는 피드백을 묻지 않는다")
	void noFeedbackRequestAfterSkip() {
		subscribe();
		Long id = planAt(OpenMeteoNight.nights(TONIGHT, 90, 0, 0));
		planApplicationService.skipFeedback(member.getId(), id);

		clock.setTo(NEXT_NOON);
		assertThat(planWatchApplicationService.askFeedback()).isZero();
		assertThat(pushes).isEmpty();
	}

	@Test
	@DisplayName("좋은 밤 알림은 그 밤에 계획한 곳을 빼고 본다. 다른 곳만 맑으면 그곳을 알린다")
	void goodNightAlertSkipsPlannedPlace() {
		subscribe();
		AlertSetting setting = new AlertSetting(member, clock.instant());
		setting.change(true, RecommendationLevel.GOOD, RecommendationPolicy.DEFAULT, clock.instant());
		alertSettingRepository.save(setting);
		bookmarkRepository.save(new Bookmark(member, BookmarkType.SPOT, observationRepository.findById(1L).orElseThrow(),
			null, null, null, null, null));
		planAt(OpenMeteoNight.nights(TONIGHT, 90, 0, 90));

		clock.setTo(EVE_20);
		assertThat(nightAlertApplicationService.run(AlertRun.EVENING)).isZero();
		assertThat(pushes).isEmpty();

		bookmarkRepository.save(new Bookmark(member, BookmarkType.CUSTOM, null, "안반데기 아래 공터", 37.70, 128.74,
			"강릉", null));
		assertThat(nightAlertApplicationService.run(AlertRun.EVENING)).isEqualTo(1);
		assertThat((String) JsonPath.read(PHONE.read(pushes.get(0)), "$.body")).startsWith("안반데기 아래 공터.");
	}

	@Test
	@DisplayName("그 밤 30일 뒤에 출발지를 지운다")
	void erasesOldOrigins() {
		freshForecast(OpenMeteoNight.nights(TONIGHT, 90, 0, 0));
		Long id = planApplicationService.create(new CreatePlanCommand(member.getId(), PLAN_NIGHT, 1L, null, null, null,
			new PlanOrigin(37.5665, 126.978, "서울"))).id();

		clock.setTo(Instant.parse("2026-12-10T03:00:00Z"));
		assertThat(planWatchApplicationService.eraseOldOrigins()).isZero();
		clock.setTo(Instant.parse("2026-12-11T03:00:00Z"));
		assertThat(planWatchApplicationService.eraseOldOrigins()).isEqualTo(1);

		NightPlan plan = nightPlanRepository.findById(id).orElseThrow();
		assertThat(plan.getOriginLatitude()).isNull();
		assertThat(plan.getOriginName()).isNull();
	}

	/** 지금 예보로 내일 밤(11-10) 안반데기 계획을 만든다 */
	private Long planAt(String body) {
		freshForecast(body);
		return planApplicationService.create(new CreatePlanCommand(member.getId(), PLAN_NIGHT, 1L, null, null, null,
			null)).id();
	}

	private List<PlanSnapshotKind> kinds(Long planId) {
		return planSnapshotRepository.findAllByPlan_IdOrderByIdAsc(planId).stream().map(PlanSnapshot::getKind).toList();
	}

	private void subscribe() {
		pushSubscriptionRepository.save(new PushSubscription(member, PHONE.endpoint(), TestPushDevice.P256DH,
			TestPushDevice.AUTH, clock.instant()));
	}

	/** 예보는 모델 실행 시각으로 캐시되므로, 다른 날씨를 주려면 캐시와 대체 응답을 비운다 */
	private void freshForecast(String body) {
		flushRedis();
		externalApi.reset();
		externalApi.openMeteoModelMetaReturns("meta-ecmwf-ifs-20261123.json");
		externalApi.openMeteoForecastReturnsBodyForOthers(body);
		pushes = externalApi.pushServiceAccepts(PHONE.endpoint());
	}

	private void clear() {
		feedbackRepository.deleteAllInBatch();
		planSnapshotRepository.deleteAllInBatch();
		nightPlanRepository.deleteAllInBatch();
		nightAlertRepository.deleteAllInBatch();
		pushSubscriptionRepository.deleteAllInBatch();
		alertSettingRepository.deleteAllInBatch();
	}
}
