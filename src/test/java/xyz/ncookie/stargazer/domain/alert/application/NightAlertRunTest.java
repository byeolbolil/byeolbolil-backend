package xyz.ncookie.stargazer.domain.alert.application;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.mock.http.client.MockClientHttpRequest;

import com.jayway.jsonpath.JsonPath;

import xyz.ncookie.stargazer.domain.alert.entity.AlertSetting;
import xyz.ncookie.stargazer.domain.alert.entity.NightAlert;
import xyz.ncookie.stargazer.domain.alert.entity.NightAlertKind;
import xyz.ncookie.stargazer.domain.alert.entity.PushSubscription;
import xyz.ncookie.stargazer.domain.alert.model.AlertRun;
import xyz.ncookie.stargazer.domain.alert.repository.AlertSettingRepository;
import xyz.ncookie.stargazer.domain.alert.repository.NightAlertRepository;
import xyz.ncookie.stargazer.domain.alert.repository.PushSubscriptionRepository;
import xyz.ncookie.stargazer.domain.alert.webpush.TestPushDevice;
import xyz.ncookie.stargazer.domain.bookmark.entity.Bookmark;
import xyz.ncookie.stargazer.domain.bookmark.entity.BookmarkType;
import xyz.ncookie.stargazer.domain.bookmark.repository.BookmarkRepository;
import xyz.ncookie.stargazer.domain.member.entity.Member;
import xyz.ncookie.stargazer.domain.member.repository.MemberRepository;
import xyz.ncookie.stargazer.domain.recommend.model.RecommendationLevel;
import xyz.ncookie.stargazer.domain.recommend.model.RecommendationPolicy;
import xyz.ncookie.stargazer.domain.spot.entity.ObservationSpot;
import xyz.ncookie.stargazer.domain.spot.repository.ObservationRepository;
import xyz.ncookie.stargazer.support.IntegrationTestSupport;
import xyz.ncookie.stargazer.support.OpenMeteoNight;

/**
 * 고정한 예보로 20:00과 15:00의 실행을 재현하고, 푸시 서비스로 나간 요청을 풀어 본다.
 *
 * 2026-11-09는 삭이라 그 뒤 며칠은 달이 등급을 낮추지 않는다(NightArchiveTest와 같은 밤).
 * 1번은 강릉 안반데기다(data.sql). 겨울 통제는 이 날짜에 걸리지 않는다.
 */
class NightAlertRunTest extends IntegrationTestSupport {

	private static final LocalDate TONIGHT = LocalDate.of(2026, 11, 9);
	private static final LocalDate TOMORROW = TONIGHT.plusDays(1);
	/** 한국 시간 2026-11-09 20:00 */
	private static final Instant EVENING = Instant.parse("2026-11-09T11:00:00Z");
	/** 한국 시간 2026-11-10 15:00 */
	private static final Instant NEXT_AFTERNOON = Instant.parse("2026-11-10T06:00:00Z");

	private static final TestPushDevice PHONE = new TestPushDevice("https://fcm.googleapis.com/fcm/send/run-phone");
	private static final TestPushDevice OTHER_PHONE = new TestPushDevice("https://web.push.apple.com/run-other");
	private static final TestPushDevice BROKEN = new TestPushDevice("https://fcm.googleapis.com/fcm/send/run-broken");

	@Autowired
	private NightAlertApplicationService nightAlertApplicationService;

	@Autowired
	private MemberRepository memberRepository;

	@Autowired
	private BookmarkRepository bookmarkRepository;

	@Autowired
	private ObservationRepository observationRepository;

	@Autowired
	private PushSubscriptionRepository pushSubscriptionRepository;

	@Autowired
	private AlertSettingRepository alertSettingRepository;

	@Autowired
	private NightAlertRepository nightAlertRepository;

	private Member member;

	@BeforeEach
	void setUp() {
		clearAlerts();
		bookmarkRepository.deleteAllInBatch();
		memberRepository.deleteAllInBatch();
		member = memberRepository.save(Member.local("night@example.com", "password", "별지기"));
		clock.setTo(EVENING);
	}

	@AfterEach
	void tearDown() {
		clearAlerts();
		bookmarkRepository.deleteAllInBatch();
	}

	@Test
	@DisplayName("20:00에 내일 밤이 맑으면 예고를 한 건 보낸다. 누르면 그 명소의 그 밤이 열리고, 다시 돌아도 또 보내지 않는다")
	void eveningPreview() {
		enable(member, PHONE, RecommendationLevel.GOOD);
		saveSpot(member, 1L);
		forecast(OpenMeteoNight.nights(TONIGHT, 90, 0, 90));
		List<MockClientHttpRequest> pushes = externalApi.pushServiceAccepts(PHONE.endpoint());

		assertThat(nightAlertApplicationService.run(AlertRun.EVENING)).isEqualTo(1);

		assertThat(pushes).hasSize(1);
		String payload = PHONE.read(pushes.get(0));
		assertThat((String) JsonPath.read(payload, "$.title")).isEqualTo("내일 밤 별 보기 아주 좋아요");
		assertThat((String) JsonPath.read(payload, "$.body")).startsWith("강릉 안반데기.").endsWith("부터 맑아요.");
		assertThat((String) JsonPath.read(payload, "$.url")).isEqualTo("/s/1/2026-11-10");
		assertThat((String) JsonPath.read(payload, "$.tag")).isEqualTo("night-2026-11-10");
		assertThat((String) JsonPath.read(payload, "$.kind")).isEqualTo("PREVIEW");
		assertThat(pushes.get(0).getHeaders().getFirst("TTL")).isEqualTo("43200");
		assertThat(pushes.get(0).getHeaders().getFirst("Urgency")).isEqualTo("normal");
		assertThat(pushes.get(0).getHeaders().getFirst("Authorization")).startsWith("vapid t=");
		assertThat(nightAlertRepository.findAll()).extracting(NightAlert::getNightDate, NightAlert::getKind)
			.containsExactly(org.assertj.core.groups.Tuple.tuple(TOMORROW, NightAlertKind.PREVIEW));

		assertThat(nightAlertApplicationService.run(AlertRun.EVENING)).isZero();
		assertThat(pushes).hasSize(1);
	}

	@Test
	@DisplayName("제공자에서 연결을 끊은 회원(연결 해제됨)에게는 알림을 보내지 않고, 다시 로그인해 표시가 지워지면 보낸다")
	void skipsUnlinkedMember() {
		enable(member, PHONE, RecommendationLevel.GOOD);
		saveSpot(member, 1L);
		forecast(OpenMeteoNight.nights(TONIGHT, 90, 0, 90));
		List<MockClientHttpRequest> pushes = externalApi.pushServiceAccepts(PHONE.endpoint());
		member.markUnlinked(clock.instant());
		memberRepository.save(member);

		assertThat(nightAlertApplicationService.run(AlertRun.EVENING)).isZero();
		assertThat(pushes).isEmpty();

		member.relink();
		memberRepository.save(member);

		assertThat(nightAlertApplicationService.run(AlertRun.EVENING)).isEqualTo(1);
		assertThat(pushes).hasSize(1);
	}

	@Test
	@DisplayName("예고한 밤이 다음 날 15:00에 흐려졌으면 예고의 주소로 취소를 보낸다")
	void cancelAfterPreview() {
		enable(member, PHONE, RecommendationLevel.GOOD);
		saveSpot(member, 1L);
		forecast(OpenMeteoNight.nights(TONIGHT, 90, 0));
		List<MockClientHttpRequest> pushes = externalApi.pushServiceAccepts(PHONE.endpoint());
		nightAlertApplicationService.run(AlertRun.EVENING);

		clock.setTo(NEXT_AFTERNOON);
		freshForecast(OpenMeteoNight.nights(TOMORROW, 95));
		pushes = externalApi.pushServiceAccepts(PHONE.endpoint());

		assertThat(nightAlertApplicationService.run(AlertRun.AFTERNOON)).isEqualTo(1);

		assertThat(pushes).hasSize(1);
		String payload = PHONE.read(pushes.get(0));
		assertThat((String) JsonPath.read(payload, "$.kind")).isEqualTo("CANCEL");
		assertThat((String) JsonPath.read(payload, "$.title")).isEqualTo("오늘 밤은 별 보기 어려워졌어요");
		assertThat((String) JsonPath.read(payload, "$.url")).isEqualTo("/s/1/2026-11-10");
		assertThat(pushes.get(0).getHeaders().getFirst("Urgency")).isEqualTo("high");
	}

	@Test
	@DisplayName("알림을 꺼 둔 장소는 평가하지 않는다. 둘 다 맑아도 켜 둔 곳만 알리고 \"외 1곳\"을 붙이지 않는다")
	void skipsPlacesWithAlertOff() {
		enable(member, PHONE, RecommendationLevel.GOOD);
		turnOff(saveSpot(member, 1L));
		saveCustom(member, "안반데기 아래 공터", 37.63, 128.74);
		forecast(OpenMeteoNight.nights(TONIGHT, 90, 0, 90));
		List<MockClientHttpRequest> pushes = externalApi.pushServiceAccepts(PHONE.endpoint());

		assertThat(nightAlertApplicationService.run(AlertRun.EVENING)).isEqualTo(1);

		String payload = PHONE.read(pushes.get(0));
		assertThat((String) JsonPath.read(payload, "$.body")).startsWith("안반데기 아래 공터.");
		assertThat((String) JsonPath.read(payload, "$.url")).isEqualTo("/at/37.63,128.74/2026-11-10");
	}

	@Test
	@DisplayName("저장한 곳의 알림을 모두 끄면 맑은 밤이어도 보내지 않는다")
	void nothingWhenAllPlacesOff() {
		enable(member, PHONE, RecommendationLevel.GOOD);
		turnOff(saveSpot(member, 1L));
		forecast(OpenMeteoNight.nights(TONIGHT, 90, 0, 90));
		List<MockClientHttpRequest> pushes = externalApi.pushServiceAccepts(PHONE.endpoint());

		assertThat(nightAlertApplicationService.run(AlertRun.EVENING)).isZero();
		assertThat(pushes).isEmpty();
	}

	@Test
	@DisplayName("예고한 장소의 알림을 그 뒤에 끄면 다음 날 흐려져도 취소를 보내지 않는다")
	void noCancelAfterTurningPreviewedPlaceOff() {
		enable(member, PHONE, RecommendationLevel.GOOD);
		Bookmark anbandegi = saveSpot(member, 1L);
		forecast(OpenMeteoNight.nights(TONIGHT, 90, 0));
		externalApi.pushServiceAccepts(PHONE.endpoint());
		assertThat(nightAlertApplicationService.run(AlertRun.EVENING)).isEqualTo(1);

		turnOff(anbandegi);
		clock.setTo(NEXT_AFTERNOON);
		freshForecast(OpenMeteoNight.nights(TOMORROW, 95));
		List<MockClientHttpRequest> pushes = externalApi.pushServiceAccepts(PHONE.endpoint());

		assertThat(nightAlertApplicationService.run(AlertRun.AFTERNOON)).isZero();
		assertThat(pushes).isEmpty();
	}

	@Test
	@DisplayName("15:00에 오늘 밤이 맑으면 예고가 없었어도 확정을 보낸다. 직접 고른 자리는 좌표 주소로 연다")
	void afternoonConfirm() {
		clock.setTo(NEXT_AFTERNOON);
		enable(member, PHONE, RecommendationLevel.GOOD);
		saveCustom(member, "안반데기 아래 공터", 37.63, 128.74);
		forecast(OpenMeteoNight.nights(TOMORROW, 0));
		List<MockClientHttpRequest> pushes = externalApi.pushServiceAccepts(PHONE.endpoint());

		assertThat(nightAlertApplicationService.run(AlertRun.AFTERNOON)).isEqualTo(1);

		String payload = PHONE.read(pushes.get(0));
		assertThat((String) JsonPath.read(payload, "$.kind")).isEqualTo("CONFIRM");
		assertThat((String) JsonPath.read(payload, "$.title")).startsWith("오늘 밤 별 보기");
		assertThat((String) JsonPath.read(payload, "$.url")).isEqualTo("/at/37.63,128.74/2026-11-10");
		assertThat(nightAlertApplicationService.run(AlertRun.AFTERNOON)).isZero();
		assertThat(pushes).hasSize(1);
	}

	@Test
	@DisplayName("한 사람의 기기가 실패해도 다음 사람은 받는다. 410으로 답한 구독은 지우고, 저장한 곳이 없거나 알림을 끈 사람은 건너뛴다")
	void oneFailureDoesNotBlockOthers() {
		Member broken = memberRepository.save(Member.local("broken@example.com", "password", "고장난 폰"));
		Member other = memberRepository.save(Member.local("other@example.com", "password", "다른 사람"));
		Member empty = memberRepository.save(Member.local("empty@example.com", "password", "빈 사람"));
		Member off = memberRepository.save(Member.local("off@example.com", "password", "끈 사람"));
		enable(broken, BROKEN, RecommendationLevel.GOOD);
		saveSpot(broken, 1L);
		enable(other, OTHER_PHONE, RecommendationLevel.GOOD);
		saveSpot(other, 1L);
		enable(empty, PHONE, RecommendationLevel.GOOD);
		enable(off, new TestPushDevice("https://fcm.googleapis.com/fcm/send/run-off"), RecommendationLevel.GOOD);
		saveSpot(off, 1L);
		alertSettingRepository.findByMember_Id(off.getId()).ifPresent(setting -> {
			setting.change(false, RecommendationLevel.GOOD, RecommendationPolicy.DEFAULT, clock.instant());
			alertSettingRepository.save(setting);
		});
		forecast(OpenMeteoNight.nights(TONIGHT, 90, 0));
		List<MockClientHttpRequest> gone = externalApi.pushServiceAnswers(BROKEN.endpoint(), HttpStatus.GONE);
		List<MockClientHttpRequest> delivered = externalApi.pushServiceAccepts(OTHER_PHONE.endpoint());

		assertThat(nightAlertApplicationService.run(AlertRun.EVENING)).isEqualTo(1);

		assertThat(gone).hasSize(1);
		assertThat(delivered).hasSize(1);
		assertThat(pushSubscriptionRepository.findAllByMember_Id(broken.getId())).isEmpty();
		assertThat(nightAlertRepository.findAll()).extracting(alert -> alert.getMember().getId())
			.containsExactly(other.getId());
	}

	@Test
	@DisplayName("등급은 알림 설정에 저장한 맑은 시간 기준으로 매긴다. 기준을 8시간으로 두면 같은 밤이 STRONG에 못 미친다")
	void usesSavedPolicy() {
		enable(member, PHONE, RecommendationLevel.STRONG);
		saveSpot(member, 1L);
		// 내일 저녁 6시부터 새벽 2시까지만 맑고 나머지는 흐리다
		int[] clouds = new int[48];
		java.util.Arrays.fill(clouds, 95);
		for (int hour = 24; hour < 32; hour++) {
			clouds[hour] = 0;
		}
		forecast(OpenMeteoNight.body(TONIGHT, clouds, 60));
		List<MockClientHttpRequest> pushes = externalApi.pushServiceAccepts(PHONE.endpoint());
		changePolicy(member, new RecommendationPolicy(8, LocalTime.of(2, 0)));

		assertThat(nightAlertApplicationService.run(AlertRun.EVENING)).isZero();
		assertThat(pushes).isEmpty();

		changePolicy(member, RecommendationPolicy.DEFAULT);
		assertThat(nightAlertApplicationService.run(AlertRun.EVENING)).isEqualTo(1);
		assertThat((String) JsonPath.read(PHONE.read(pushes.get(0)), "$.title")).isEqualTo("내일 밤 별 보기 아주 좋아요");
	}

	private void changePolicy(Member who, RecommendationPolicy policy) {
		AlertSetting setting = alertSettingRepository.findByMember_Id(who.getId()).orElseThrow();
		setting.change(true, setting.getMinLevel(), policy, clock.instant());
		alertSettingRepository.save(setting);
	}

	private void enable(Member who, TestPushDevice device, RecommendationLevel level) {
		pushSubscriptionRepository.save(new PushSubscription(who, device.endpoint(), TestPushDevice.P256DH,
			TestPushDevice.AUTH, clock.instant()));
		AlertSetting setting = new AlertSetting(who, clock.instant());
		setting.change(true, level, RecommendationPolicy.DEFAULT, clock.instant());
		alertSettingRepository.save(setting);
	}

	private Bookmark saveSpot(Member who, long spotId) {
		ObservationSpot spot = observationRepository.findById(spotId).orElseThrow();
		return bookmarkRepository.save(new Bookmark(who, BookmarkType.SPOT, spot, null, null, null, null, null));
	}

	private void turnOff(Bookmark bookmark) {
		bookmark.changeAlert(false);
		bookmarkRepository.save(bookmark);
	}

	private void saveCustom(Member who, String name, double latitude, double longitude) {
		bookmarkRepository.save(new Bookmark(who, BookmarkType.CUSTOM, null, name, latitude, longitude, "서울", null));
	}

	private void forecast(String body) {
		externalApi.openMeteoModelMetaReturns("meta-ecmwf-ifs-20261123.json");
		externalApi.openMeteoForecastReturnsBodyForOthers(body);
	}

	/** 예보는 모델 실행 시각으로 캐시되므로, 다른 날씨를 주려면 캐시와 대체 응답을 비운다 */
	private void freshForecast(String body) {
		flushRedis();
		externalApi.reset();
		forecast(body);
	}

	private void clearAlerts() {
		nightAlertRepository.deleteAllInBatch();
		pushSubscriptionRepository.deleteAllInBatch();
		alertSettingRepository.deleteAllInBatch();
	}
}
