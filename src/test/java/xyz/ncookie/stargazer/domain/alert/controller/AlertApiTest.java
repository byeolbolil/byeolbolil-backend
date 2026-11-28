package xyz.ncookie.stargazer.domain.alert.controller;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.mock.http.client.MockClientHttpRequest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

import com.jayway.jsonpath.JsonPath;

import xyz.ncookie.stargazer.domain.alert.repository.AlertSettingRepository;
import xyz.ncookie.stargazer.domain.alert.repository.NightAlertRepository;
import xyz.ncookie.stargazer.domain.alert.repository.PushSubscriptionRepository;
import xyz.ncookie.stargazer.domain.alert.webpush.TestPushDevice;
import xyz.ncookie.stargazer.domain.bookmark.repository.BookmarkRepository;
import xyz.ncookie.stargazer.domain.member.entity.Member;
import xyz.ncookie.stargazer.domain.member.repository.MemberRepository;
import xyz.ncookie.stargazer.global.security.jwt.JwtTokenProvider;
import xyz.ncookie.stargazer.support.IntegrationTestSupport;

/**
 * 푸시 구독과 알림 설정 API의 응답을 고정한다. 푸시 서비스는 ExternalApiStubs가 가로챈다.
 */
class AlertApiTest extends IntegrationTestSupport {

	private static final String PASSWORD = "password1234";
	private static final String TEST_PUBLIC_KEY =
		"BDaFzzJ0iulXEi7ADj4bfzX2wNVniLr-v5qZv3gR3B41czBa_3UFjETDDnyqiexryMuMI6RoAtdDYlsU6bje-wI";
	private static final TestPushDevice PHONE = new TestPushDevice("https://fcm.googleapis.com/fcm/send/phone-1:APA91b");

	@Autowired
	private MemberRepository memberRepository;

	@Autowired
	private BookmarkRepository bookmarkRepository;

	@Autowired
	private PushSubscriptionRepository pushSubscriptionRepository;

	@Autowired
	private AlertSettingRepository alertSettingRepository;

	@Autowired
	private NightAlertRepository nightAlertRepository;

	@Autowired
	private JwtTokenProvider jwtTokenProvider;

	@Autowired
	private PasswordEncoder passwordEncoder;

	private Member member;
	private Member stranger;

	@BeforeEach
	void setUp() {
		clearAlerts();
		bookmarkRepository.deleteAllInBatch();
		memberRepository.deleteAllInBatch();
		member = memberRepository.save(Member.local("alert@example.com", passwordEncoder.encode(PASSWORD), "별지기"));
		stranger = memberRepository.save(Member.local("stranger@example.com", "password", "지나가는 사람"));
	}

	/** 다른 테스트가 회원을 지울 때 알림 줄이 남아 있으면 외래 키에 걸린다 */
	@AfterEach
	void tearDown() {
		clearAlerts();
	}

	@Test
	@DisplayName("GET /api/v1/push/key: 로그인하지 않아도 VAPID 공개키를 준다")
	void publicKey() {
		assertThat(mvc.get().uri("/api/v1/push/key").exchange()).hasStatusOk().bodyJson().isStrictlyEqualTo("""
			{
			  "success": true,
			  "status": 200,
			  "message": "요청이 성공적으로 처리되었습니다.",
			  "data": { "publicKey": "%s" }
			}
			""".formatted(TEST_PUBLIC_KEY));
	}

	@Nested
	@DisplayName("PUT /api/v1/push/subscriptions")
	class Register {

		@Test
		@DisplayName("로그인하지 않으면 401이다")
		void requiresLogin() {
			assertThat(mvc.put().uri("/api/v1/push/subscriptions")
				.contentType(MediaType.APPLICATION_JSON).content(PHONE.subscriptionJson()).exchange()).hasStatus(401);
		}

		@Test
		@DisplayName("같은 기기를 다시 등록하면 한 줄을 고쳐 쓰고, 다른 사람이 등록하면 그 사람의 것이 된다")
		void sameEndpointIsOneRow() {
			assertThat(register(member, PHONE.subscriptionJson())).hasStatusOk();
			assertThat(register(member, PHONE.subscriptionJson())).hasStatusOk();
			assertThat(pushSubscriptionRepository.findAllByMember_Id(member.getId())).hasSize(1);

			assertThat(register(stranger, PHONE.subscriptionJson())).hasStatusOk();
			assertThat(pushSubscriptionRepository.count()).isEqualTo(1);
			assertThat(pushSubscriptionRepository.findAllByMember_Id(stranger.getId())).hasSize(1);
		}

		@Test
		@DisplayName("한 사람의 구독은 10개까지다. 넘으면 가장 오래 갱신하지 않은 것부터 지운다")
		void capsSubscriptionsPerMember() {
			java.time.Instant start = java.time.Instant.parse("2026-12-10T00:00:00Z");
			for (int i = 0; i < 12; i++) {
				clock.setTo(start.plusSeconds(60L * i));
				assertThat(register(member, device(i).subscriptionJson())).hasStatusOk();
			}
			clock.setTo(start.plusSeconds(60L * 12));
			register(member, device(2).subscriptionJson());
			clock.setTo(start.plusSeconds(60L * 13));
			register(member, device(12).subscriptionJson());

			assertThat(pushSubscriptionRepository.findAllByMember_Id(member.getId()))
				.extracting(s -> s.getEndpoint())
				.containsExactlyInAnyOrder(java.util.stream.IntStream.of(2, 5, 6, 7, 8, 9, 10, 11, 12, 4)
					.mapToObj(i -> device(i).endpoint()).toArray(String[]::new));
		}

		@Test
		@DisplayName("알림이 이미 켜진 사람이 새 기기를 등록하면 그 기기에만 확인 알림을 보낸다. 다시 등록하면 보내지 않는다")
		void confirmationToNewDeviceWhenAlreadyOn() {
			TestPushDevice tablet = device(100);
			List<MockClientHttpRequest> phonePushes = externalApi.pushServiceAccepts(PHONE.endpoint());
			List<MockClientHttpRequest> tabletPushes = externalApi.pushServiceAccepts(tablet.endpoint());
			register(member, PHONE.subscriptionJson());
			putSettings(member, "{ \"enabled\": true }");
			assertThat(phonePushes).hasSize(1);

			assertThat(register(member, tablet.subscriptionJson())).hasStatusOk();
			assertThat(putSettings(member, "{ \"enabled\": true }")).hasStatusOk();
			assertThat(tabletPushes).hasSize(1);
			assertThat((String) JsonPath.read(tablet.read(tabletPushes.get(0)), "$.title")).isEqualTo("별볼일 알림을 켰어요");
			assertThat(phonePushes).hasSize(1);

			register(member, tablet.subscriptionJson());
			assertThat(tabletPushes).hasSize(1);
		}

		@Test
		@DisplayName("알림이 꺼져 있으면 기기를 등록해도 확인 알림을 보내지 않는다")
		void noConfirmationWhenOff() {
			List<MockClientHttpRequest> pushes = externalApi.pushServiceAccepts(PHONE.endpoint());
			register(member, PHONE.subscriptionJson());
			assertThat(pushes).isEmpty();
		}

		@Test
		@DisplayName("알려진 푸시 서비스가 아닌 주소는 400이다. 서버가 아무 주소로나 요청을 보내지 않게 한다")
		void rejectsUnknownHost() {
			for (String endpoint : List.of("https://evil.example.com/push", "http://fcm.googleapis.com/fcm/send/x",
				"https://fcm.googleapis.com.evil.example/x", "https://user@fcm.googleapis.com/x")) {
				assertThat(register(member, new TestPushDevice(endpoint).subscriptionJson()))
					.hasStatus(400).bodyJson().extractingPath("$.message").isEqualTo("지원하지 않는 푸시 서비스입니다.");
			}
			assertThat(register(member, new TestPushDevice("https://web.push.apple.com/QGuQ").subscriptionJson()))
				.hasStatusOk();
		}

		@Test
		@DisplayName("곡선 위의 점이 아닌 p256dh나 16바이트가 아닌 auth는 400이다")
		void rejectsBadKeys() {
			String badPoint = PHONE.subscriptionJson().replace(TestPushDevice.P256DH,
				TestPushDevice.P256DH.substring(0, TestPushDevice.P256DH.length() - 2) + "AA");
			String shortAuth = PHONE.subscriptionJson().replace(TestPushDevice.AUTH, "AAAA");

			assertThat(register(member, badPoint)).hasStatus(400);
			assertThat(register(member, shortAuth)).hasStatus(400);
			assertThat(register(member, "{ \"endpoint\": \"" + PHONE.endpoint() + "\" }")).hasStatus(400);
			assertThat(pushSubscriptionRepository.count()).isZero();
		}
	}

	@Nested
	@DisplayName("DELETE /api/v1/push/subscriptions")
	class Unregister {

		@Test
		@DisplayName("다른 사람의 구독은 403이고 지워지지 않는다")
		void cannotDeleteOthers() {
			register(member, PHONE.subscriptionJson());

			assertThat(unregister(stranger, PHONE.endpoint())).hasStatus(403)
				.bodyJson().extractingPath("$.message").isEqualTo("다른 사람의 구독입니다.");
			assertThat(pushSubscriptionRepository.findAllByMember_Id(member.getId())).hasSize(1);
		}

		@Test
		@DisplayName("내 구독을 지운다. 이미 없는 구독을 다시 지워도 200이다")
		void deletesOwn() {
			register(member, PHONE.subscriptionJson());

			assertThat(unregister(member, PHONE.endpoint())).hasStatusOk();
			assertThat(unregister(member, PHONE.endpoint())).hasStatusOk();
			assertThat(pushSubscriptionRepository.count()).isZero();
		}
	}

	@Nested
	@DisplayName("/api/v1/alerts/settings")
	class Settings {

		@Test
		@DisplayName("설정한 적이 없으면 꺼져 있고 기본값이다")
		void defaults() {
			assertThat(mvc.get().uri("/api/v1/alerts/settings").header("Authorization", bearer(member)).exchange())
				.hasStatusOk().bodyJson().isStrictlyEqualTo("""
					{
					  "success": true,
					  "status": 200,
					  "message": "요청이 성공적으로 처리되었습니다.",
					  "data": { "enabled": false, "minLevel": "GOOD", "minClearHours": 3, "preferBefore": "02:00", "devices": 0 }
					}
					""");
		}

		@Test
		@DisplayName("처음 켜면 등록한 기기에 확인 알림을 한 건 보낸다. 켠 채로 기준만 바꾸면 보내지 않고, 껐다 켜면 다시 보낸다")
		void confirmationOnTurningOn() {
			List<MockClientHttpRequest> pushes = externalApi.pushServiceAccepts(PHONE.endpoint());
			register(member, PHONE.subscriptionJson());

			assertThat(putSettings(member, "{ \"enabled\": true, \"minLevel\": \"STRONG\", \"minClearHours\": 4, \"preferBefore\": \"23:30\" }"))
				.hasStatusOk().bodyJson().extractingPath("$.data").isEqualTo(java.util.Map.of(
					"enabled", true, "minLevel", "STRONG", "minClearHours", 4, "preferBefore", "23:30", "devices", 1));
			assertThat(pushes).hasSize(1);
			String payload = PHONE.read(pushes.get(0));
			assertThat((String) JsonPath.read(payload, "$.title")).isEqualTo("별볼일 알림을 켰어요");
			assertThat((String) JsonPath.read(payload, "$.url")).isEqualTo("/");
			assertThat((String) JsonPath.read(payload, "$.kind")).isEqualTo("ENABLED");
			assertThat(pushes.get(0).getHeaders().getFirst("Authorization")).startsWith("vapid t=").endsWith("k=" + TEST_PUBLIC_KEY);
			assertThat(pushes.get(0).getHeaders().getFirst("Content-Encoding")).isEqualTo("aes128gcm");
			assertThat(pushes.get(0).getHeaders().getFirst("TTL")).isEqualTo("3600");

			putSettings(member, "{ \"enabled\": true, \"minLevel\": \"GOOD\" }");
			assertThat(pushes).hasSize(1);

			putSettings(member, "{ \"enabled\": false }");
			putSettings(member, "{ \"enabled\": true }");
			assertThat(pushes).hasSize(2);
		}

		@Test
		@DisplayName("빠진 값은 기본값으로 채운다")
		void fillsDefaults() {
			assertThat(putSettings(member, "{ \"enabled\": true }")).hasStatusOk().bodyJson().extractingPath("$.data")
				.isEqualTo(java.util.Map.of(
					"enabled", true, "minLevel", "GOOD", "minClearHours", 3, "preferBefore", "02:00", "devices", 0));
		}

		@Test
		@DisplayName("기준 등급이 GOOD과 STRONG이 아니거나 값이 범위 밖이면 400이다")
		void rejectsInvalid() {
			assertThat(putSettings(member, "{ \"enabled\": true, \"minLevel\": \"MAYBE\" }")).hasStatus(400)
				.bodyJson().extractingPath("$.message").isEqualTo("알림 기준은 GOOD이나 STRONG이어야 합니다.");
			assertThat(putSettings(member, "{ \"enabled\": true, \"preferBefore\": \"25:00\" }")).hasStatus(400);
			assertThat(putSettings(member, "{ \"enabled\": true, \"minClearHours\": 9 }")).hasStatus(400);
			assertThat(putSettings(member, "{ \"minLevel\": \"GOOD\" }")).hasStatus(400);
			assertThat(alertSettingRepository.count()).isZero();
		}

		@Test
		@DisplayName("로그인하지 않으면 401이다")
		void requiresLogin() {
			assertThat(mvc.get().uri("/api/v1/alerts/settings").exchange()).hasStatus(401);
		}
	}

	@Test
	@DisplayName("탈퇴하면 구독과 설정도 지운다")
	void withdrawalDeletesAlerts() {
		externalApi.pushServiceAccepts(PHONE.endpoint());
		register(member, PHONE.subscriptionJson());
		putSettings(member, "{ \"enabled\": true }");

		assertThat(mvc.delete().uri("/api/v1/members/me").header("Authorization", bearer(member))
			.contentType(MediaType.APPLICATION_JSON).content("{ \"password\": \"" + PASSWORD + "\" }").exchange())
			.hasStatusOk();

		assertThat(pushSubscriptionRepository.count()).isZero();
		assertThat(alertSettingRepository.count()).isZero();
	}

	private static TestPushDevice device(int n) {
		return new TestPushDevice("https://fcm.googleapis.com/fcm/send/device-" + n + ":APA91b");
	}

	private MvcTestResult register(Member who, String body) {
		return mvc.put().uri("/api/v1/push/subscriptions").header("Authorization", bearer(who))
			.contentType(MediaType.APPLICATION_JSON).content(body).exchange();
	}

	private MvcTestResult unregister(Member who, String endpoint) {
		return mvc.delete().uri("/api/v1/push/subscriptions").header("Authorization", bearer(who))
			.contentType(MediaType.APPLICATION_JSON).content("{ \"endpoint\": \"" + endpoint + "\" }").exchange();
	}

	private MvcTestResult putSettings(Member who, String body) {
		return mvc.put().uri("/api/v1/alerts/settings").header("Authorization", bearer(who))
			.contentType(MediaType.APPLICATION_JSON).content(body).exchange();
	}

	private String bearer(Member who) {
		return "Bearer " + jwtTokenProvider.createAccessToken(who.getId());
	}

	private void clearAlerts() {
		nightAlertRepository.deleteAllInBatch();
		pushSubscriptionRepository.deleteAllInBatch();
		alertSettingRepository.deleteAllInBatch();
	}
}
