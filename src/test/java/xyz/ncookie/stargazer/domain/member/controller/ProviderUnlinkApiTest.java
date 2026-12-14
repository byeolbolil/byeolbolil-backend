package xyz.ncookie.stargazer.domain.member.controller;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;

import javax.crypto.Cipher;
import javax.crypto.Mac;
import javax.crypto.spec.IvParameterSpec;
import javax.crypto.spec.SecretKeySpec;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.json.AbstractJsonContentAssert;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

import com.jayway.jsonpath.JsonPath;

import jakarta.servlet.http.Cookie;

import xyz.ncookie.stargazer.domain.alert.entity.AlertSetting;
import xyz.ncookie.stargazer.domain.alert.repository.AlertSettingRepository;
import xyz.ncookie.stargazer.domain.bookmark.entity.Bookmark;
import xyz.ncookie.stargazer.domain.bookmark.entity.BookmarkType;
import xyz.ncookie.stargazer.domain.bookmark.repository.BookmarkRepository;
import xyz.ncookie.stargazer.domain.member.application.MemberApplicationService;
import xyz.ncookie.stargazer.domain.member.entity.AuthProvider;
import xyz.ncookie.stargazer.domain.member.entity.Member;
import xyz.ncookie.stargazer.domain.member.repository.MemberRepository;
import xyz.ncookie.stargazer.domain.recommend.model.RecommendationLevel;
import xyz.ncookie.stargazer.domain.recommend.model.RecommendationPolicy;
import xyz.ncookie.stargazer.domain.report.repository.ObservationReportRepository;
import xyz.ncookie.stargazer.global.security.jwt.JwtTokenProvider;
import xyz.ncookie.stargazer.global.security.redis.RefreshTokenRedisRepository;
import xyz.ncookie.stargazer.support.IntegrationTestSupport;

/**
 * 제공자가 보내는 연결 해제 알림, 연결 해제됨 회원의 후기 가리기, 30일 뒤의 삭제.
 *
 * 카카오 어드민 키와 앱 ID, 네이버 client id와 secret은 application-test.yml의 가짜 값이다.
 * 지금은 한국 시간 2026-11-28 21:00이고 1번은 강릉 안반데기다(data.sql, ReportApiTest와 같다).
 */
class ProviderUnlinkApiTest extends IntegrationTestSupport {

	private static final String KAKAO_URL = "/api/v1/provider-unlink/kakao";
	private static final String NAVER_URL = "/api/v1/provider-unlink/naver";
	private static final String KAKAO_AUTH = "KakaoAK test-kakao-admin-key";
	private static final String KAKAO_APP_ID = "123456";
	private static final String NAVER_CLIENT_ID = "test-naver-id";
	private static final String NAVER_CLIENT_SECRET = "test-naver-secret";
	private static final Instant NOW = Instant.parse("2026-11-28T12:00:00Z");

	@Autowired
	private MemberRepository memberRepository;

	@Autowired
	private BookmarkRepository bookmarkRepository;

	@Autowired
	private ObservationReportRepository reportRepository;

	@Autowired
	private AlertSettingRepository alertSettingRepository;

	@Autowired
	private JwtTokenProvider jwtTokenProvider;

	@Autowired
	private RefreshTokenRedisRepository refreshTokenRedisRepository;

	@Autowired
	private MemberApplicationService memberApplicationService;

	private Member kakao;
	private Member naver;

	@BeforeEach
	void setUp() {
		cleanUp();
		kakao = memberRepository.save(Member.oauth(null, "카카오 별지기", AuthProvider.KAKAO, "4001"));
		naver = memberRepository.save(Member.oauth("n@example.com", "네이버 별지기", AuthProvider.NAVER, "naver-unique-1"));
		clock.setTo(NOW);
	}

	/** 다른 테스트가 회원을 지울 때 후기와 설정이 남아 있으면 외래 키에 걸린다 */
	@AfterEach
	void cleanUp() {
		reportRepository.deleteAllInBatch();
		alertSettingRepository.deleteAllInBatch();
		bookmarkRepository.deleteAllInBatch();
		memberRepository.deleteAllInBatch();
	}

	@Nested
	@DisplayName("카카오 연결 해제 웹훅")
	class Kakao {

		@Test
		@DisplayName("POST 폼으로 오면 회원을 연결 해제됨으로 표시하고 모든 기기의 리프레시 토큰을 지운다. 본문 없이 200이다")
		void marksAndLogsOut() {
			String phone = refreshTokenOf(kakao);
			String laptop = refreshTokenOf(kakao);

			MvcTestResult result = kakaoPost(KAKAO_AUTH, "4001");

			assertThat(result).hasStatusOk();
			assertThat(result.getResponse().getContentAsByteArray()).isEmpty();
			assertThat(memberRepository.findById(kakao.getId())).get()
				.extracting(Member::getUnlinkedAt).isEqualTo(NOW);
			assertThat(refreshTokenRedisRepository.find(phone)).isNull();
			assertThat(refreshTokenRedisRepository.find(laptop)).isNull();
		}

		@Test
		@DisplayName("GET 쿼리로 와도 같다")
		void get() {
			assertThat(mvc.get().uri(KAKAO_URL + "?app_id={app}&user_id={user}&referrer_type=UNLINK_FROM_APPS",
				KAKAO_APP_ID, "4001").header("Authorization", KAKAO_AUTH).exchange()).hasStatusOk();

			assertThat(memberRepository.findById(kakao.getId())).get().extracting(Member::isUnlinked).isEqualTo(true);
		}

		@Test
		@DisplayName("어드민 키가 없거나 틀리면 401이고 아무도 표시하지 않는다")
		void wrongKey() {
			assertThat(kakaoPost(null, "4001")).hasStatus(401);
			assertThat(kakaoPost("KakaoAK wrong-key", "4001")).hasStatus(401);
			assertThat(kakaoPost("Bearer " + jwtTokenProvider.createAccessToken(kakao.getId()), "4001")).hasStatus(401);

			assertThat(memberRepository.findById(kakao.getId())).get().extracting(Member::isUnlinked).isEqualTo(false);
		}

		@Test
		@DisplayName("다른 앱 ID면 401이다")
		void otherApp() {
			assertThat(mvc.post().uri(KAKAO_URL).header("Authorization", KAKAO_AUTH)
				.contentType(MediaType.APPLICATION_FORM_URLENCODED)
				.content("app_id=999&user_id=4001&referrer_type=UNLINK_FROM_APPS").exchange()).hasStatus(401);
		}

		@Test
		@DisplayName("모르는 회원번호와 같은 알림의 반복, 값이 빠진 알림도 200이다. 표시 시각은 처음 것이 남는다")
		void unknownAndRepeated() {
			assertThat(kakaoPost(KAKAO_AUTH, "99999")).hasStatusOk();
			assertThat(kakaoPost(KAKAO_AUTH, "4001")).hasStatusOk();
			clock.setTo(NOW.plus(Duration.ofHours(1)));
			assertThat(kakaoPost(KAKAO_AUTH, "4001")).hasStatusOk();
			assertThat(mvc.post().uri(KAKAO_URL).header("Authorization", KAKAO_AUTH)
				.contentType(MediaType.APPLICATION_FORM_URLENCODED).content("app_id=" + KAKAO_APP_ID).exchange())
				.hasStatusOk();

			assertThat(memberRepository.findById(kakao.getId())).get()
				.extracting(Member::getUnlinkedAt).isEqualTo(NOW);
		}

		@Test
		@DisplayName("앱 안에서 이미 탈퇴해 지운 회원에 대한 알림도 200이다")
		void alreadyDeleted() {
			memberRepository.delete(kakao);

			assertThat(kakaoPost(KAKAO_AUTH, "4001")).hasStatusOk();
		}

		@Test
		@DisplayName("회원번호가 같아도 다른 제공자의 회원은 표시하지 않는다")
		void otherProvider() {
			Member naverSameId = memberRepository.save(Member.oauth(null, "같은 번호", AuthProvider.NAVER, "4002"));

			kakaoPost(KAKAO_AUTH, "4002");

			assertThat(memberRepository.findById(naverSameId.getId())).get()
				.extracting(Member::isUnlinked).isEqualTo(false);
		}
	}

	@Nested
	@DisplayName("네이버 연결 끊기 알림")
	class Naver {

		@Test
		@DisplayName("서명이 맞으면 식별자를 풀어 회원을 표시하고, 본문 없는 204로 답한다")
		void marks() throws Exception {
			String token = refreshTokenOf(naver);

			MvcTestResult result = naverPost(signedNaverForm("naver-unique-1", NOW.getEpochSecond()));

			assertThat(result).hasStatus(204);
			assertThat(result.getResponse().getContentAsByteArray()).isEmpty();
			assertThat(memberRepository.findById(naver.getId())).get()
				.extracting(Member::getUnlinkedAt).isEqualTo(NOW);
			assertThat(refreshTokenRedisRepository.find(token)).isNull();
		}

		@Test
		@DisplayName("모르는 이용자와 같은 알림의 반복도 204다")
		void unknownAndRepeated() throws Exception {
			assertThat(naverPost(signedNaverForm("someone-else", NOW.getEpochSecond()))).hasStatus(204);
			String form = signedNaverForm("naver-unique-1", NOW.getEpochSecond());
			assertThat(naverPost(form)).hasStatus(204);
			assertThat(naverPost(form)).hasStatus(204);
		}

		@Test
		@DisplayName("서명이 틀렸거나 다른 앱이거나 5분보다 오래된 알림은 403, 값이 빠지면 400이고 아무도 표시하지 않는다")
		void rejects() throws Exception {
			String signed = signedNaverForm("naver-unique-1", NOW.getEpochSecond());

			assertThat(naverPost(signed.replaceAll("signature=[^&]+", "signature=forged"))).hasStatus(403);
			assertThat(naverPost(signed.replace("clientId=" + NAVER_CLIENT_ID, "clientId=other"))).hasStatus(403);
			assertThat(naverPost(signedNaverForm("naver-unique-1", NOW.getEpochSecond() - 600))).hasStatus(403);
			assertThat(naverPost(signed.replaceAll("&signature=[^&]+", ""))).hasStatus(400);

			assertThat(memberRepository.findById(naver.getId())).get().extracting(Member::isUnlinked).isEqualTo(false);
		}
	}

	@Nested
	@DisplayName("연결 해제됨 회원의 후기")
	class Hidden {

		@Test
		@DisplayName("명소 후기 목록과 개수, 전국 후기, 후기 하나, 프로필, 지도에서 빠진다")
		void hidesReview() {
			long reportId = writeReview(kakao);
			spotReports().extractingPath("$.data.total").isEqualTo(1);

			kakaoPost(KAKAO_AUTH, "4001");

			spotReports().extractingPath("$.data.total").isEqualTo(0);
			spotReports().extractingPath("$.data.recent").asArray().isEmpty();
			spotReports().extractingPath("$.data.counts.CLEAR").isEqualTo(0);
			assertThat(mvc.get().uri("/api/v1/reports/recent").exchange()).hasStatusOk().bodyJson()
				.extractingPath("$.data.reports").asArray().isEmpty();
			assertThat(mvc.get().uri("/api/v1/reports/{id}", reportId).exchange()).hasStatus(404);
			assertThat(mvc.get().uri("/api/v1/members/{id}/profile", kakao.getId()).exchange()).hasStatus(404);
			assertThat(mvc.get().uri("/api/v1/reports/map").exchange()).hasStatusOk().bodyJson()
				.extractingPath("$.data.points").asArray().isEmpty();
		}

		@Test
		@DisplayName("다른 회원의 후기는 그대로 보인다")
		void othersStay() {
			writeReview(kakao);
			writeReview(naver);

			kakaoPost(KAKAO_AUTH, "4001");

			spotReports().extractingPath("$.data.total").isEqualTo(1);
			spotReports().extractingPath("$.data.recent[0].nickname").isEqualTo("네이버 별지기");
		}

		@Test
		@DisplayName("남아 있던 리프레시 토큰으로는 재발급되지 않는다")
		void cannotReissue() {
			String token = jwtTokenProvider.createRefreshToken(kakao.getId());
			refreshTokenRedisRepository.save(token, kakao.getId(), JwtTokenProvider.REFRESH_EXPIRE_MS);
			Member marked = memberRepository.findById(kakao.getId()).orElseThrow();
			marked.markUnlinked(NOW);
			memberRepository.save(marked);

			assertThat(mvc.post().uri("/api/v1/auth/reissue")
				.cookie(new Cookie("refresh_token", token)).exchange()).hasStatus(401);
		}
	}

	@Nested
	@DisplayName("30일 뒤의 삭제")
	class Purge {

		@Test
		@DisplayName("꼭 30일이 지난 회원은 탈퇴와 같이 후기, 북마크, 알림 설정, 리프레시 토큰까지 지우고, 29일 23시간이면 남긴다")
		void purgesAfterThirtyDays() {
			writeReview(kakao);
			bookmarkRepository.save(new Bookmark(kakao, BookmarkType.CUSTOM, null, "뒷산", 37.5, 127.0, "서울", null));
			AlertSetting setting = new AlertSetting(kakao, NOW);
			setting.change(true, RecommendationLevel.GOOD, RecommendationPolicy.DEFAULT, NOW);
			alertSettingRepository.save(setting);
			writeReview(naver);
			mark(kakao, NOW.minus(Duration.ofDays(30)));
			mark(naver, NOW.minus(Duration.ofDays(29)).minus(Duration.ofHours(23)));
			String token = refreshTokenOf(kakao);

			int purged = memberApplicationService.purgeUnlinked();

			assertThat(purged).isEqualTo(1);
			assertThat(memberRepository.findById(kakao.getId())).isEmpty();
			assertThat(memberRepository.findById(naver.getId())).isPresent();
			assertThat(reportRepository.findAll()).extracting(r -> r.getMember().getId())
				.containsExactly(naver.getId());
			assertThat(bookmarkRepository.count()).isZero();
			assertThat(alertSettingRepository.count()).isZero();
			assertThat(refreshTokenRedisRepository.find(token)).isNull();
		}

		@Test
		@DisplayName("표시하지 않은 회원과 다시 로그인한 회원은 지우지 않는다. 제공자 연결 끊기는 부르지 않는다")
		void keepsOthers() {
			mark(naver, NOW.minus(Duration.ofDays(40)));
			Member relinked = memberRepository.findById(naver.getId()).orElseThrow();
			relinked.relink();
			memberRepository.save(relinked);

			assertThat(memberApplicationService.purgeUnlinked()).isZero();

			assertThat(memberRepository.count()).isEqualTo(2);
			externalApi.verifyAllCalled();
		}
	}

	private MvcTestResult kakaoPost(String authorization, String userId) {
		var request = mvc.post().uri(KAKAO_URL)
			.contentType(MediaType.APPLICATION_FORM_URLENCODED)
			.content("app_id=" + KAKAO_APP_ID + "&user_id=" + userId + "&referrer_type=UNLINK_FROM_APPS");
		if (authorization != null) {
			request = request.header("Authorization", authorization);
		}
		return request.exchange();
	}

	private MvcTestResult naverPost(String form) {
		return mvc.post().uri(NAVER_URL).contentType(MediaType.APPLICATION_FORM_URLENCODED).content(form).exchange();
	}

	private AbstractJsonContentAssert<?> spotReports() {
		return assertThat(mvc.get().uri("/api/v1/spots/1/reports").exchange()).hasStatusOk().bodyJson();
	}

	private void mark(Member who, Instant at) {
		Member member = memberRepository.findById(who.getId()).orElseThrow();
		member.markUnlinked(at);
		memberRepository.save(member);
	}

	private long writeReview(Member who) {
		MvcTestResult result = mvc.put().uri("/api/v1/spots/1/reports/2026-11-27")
			.header("Authorization", "Bearer " + jwtTokenProvider.createAccessToken(who.getId()))
			.contentType(MediaType.APPLICATION_JSON)
			.content("{ \"outcome\": \"CLEAR\", \"text\": \"은하수가 보였다\" }")
			.exchange();
		assertThat(result).hasStatusOk();
		return ((Number) JsonPath.read(new String(result.getResponse().getContentAsByteArray(), StandardCharsets.UTF_8),
			"$.data.reportId")).longValue();
	}

	private String refreshTokenOf(Member who) {
		String token = jwtTokenProvider.createRefreshToken(who.getId());
		refreshTokenRedisRepository.save(token, who.getId(), JwtTokenProvider.REFRESH_EXPIRE_MS);
		return token;
	}

	/** 네이버 로그인 개발가이드 4.4의 규격대로 테스트에서 직접 암호화하고 서명한 폼 본문 */
	private static String signedNaverForm(String uniqueId, long epochSeconds) throws Exception {
		byte[] key = MessageDigest.getInstance("MD5").digest(NAVER_CLIENT_SECRET.getBytes(StandardCharsets.UTF_8));
		byte[] iv = new byte[16];
		new SecureRandom().nextBytes(iv);
		Cipher cipher = Cipher.getInstance("AES/CBC/PKCS5Padding");
		cipher.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(key, "AES"), new IvParameterSpec(iv));
		byte[] encrypted = cipher.doFinal(uniqueId.getBytes(StandardCharsets.UTF_8));
		byte[] withIv = new byte[16 + encrypted.length];
		System.arraycopy(iv, 0, withIv, 0, 16);
		System.arraycopy(encrypted, 0, withIv, 16, encrypted.length);
		String encryptUniqueId = Base64.getUrlEncoder().withoutPadding().encodeToString(withIv);
		String timestamp = Long.toString(epochSeconds);

		Mac mac = Mac.getInstance("HmacSHA256");
		mac.init(new SecretKeySpec(key, "HmacSHA256"));
		String signature = Base64.getUrlEncoder().withoutPadding().encodeToString(mac.doFinal(
			("clientId=" + NAVER_CLIENT_ID + "&encryptUniqueId=" + encryptUniqueId + "&timestamp=" + timestamp)
				.getBytes(StandardCharsets.UTF_8)));
		return "clientId=" + NAVER_CLIENT_ID + "&encryptUniqueId=" + encryptUniqueId + "&timestamp=" + timestamp
			+ "&signature=" + signature;
	}
}
