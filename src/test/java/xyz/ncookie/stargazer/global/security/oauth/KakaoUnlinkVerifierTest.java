package xyz.ncookie.stargazer.global.security.oauth;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * 카카오 연결 해제 웹훅의 Authorization 헤더 확인. 카카오는 "KakaoAK {대표 어드민 키}"를 실어 보낸다.
 */
class KakaoUnlinkVerifierTest {

	private static final String ADMIN_KEY = "kakao-admin-key";
	private static final String APP_ID = "123456";

	@Test
	@DisplayName("어드민 키와 앱 ID가 맞으면 받는다")
	void accepts() {
		KakaoUnlinkVerifier verifier = new KakaoUnlinkVerifier(ADMIN_KEY, APP_ID);

		assertThat(verifier.isAuthentic("KakaoAK " + ADMIN_KEY, APP_ID)).isTrue();
	}

	@Test
	@DisplayName("헤더가 없거나, 키가 다르거나, KakaoAK가 아닌 방식이면 거절한다")
	void rejectsWrongOrMissingKey() {
		KakaoUnlinkVerifier verifier = new KakaoUnlinkVerifier(ADMIN_KEY, APP_ID);

		assertThat(verifier.isAuthentic(null, APP_ID)).isFalse();
		assertThat(verifier.isAuthentic("", APP_ID)).isFalse();
		assertThat(verifier.isAuthentic("KakaoAK other-key", APP_ID)).isFalse();
		assertThat(verifier.isAuthentic("Bearer " + ADMIN_KEY, APP_ID)).isFalse();
		assertThat(verifier.isAuthentic(ADMIN_KEY, APP_ID)).isFalse();
	}

	@Test
	@DisplayName("앱 ID를 정해 두었으면 다른 앱 ID는 거절한다")
	void rejectsOtherApp() {
		KakaoUnlinkVerifier verifier = new KakaoUnlinkVerifier(ADMIN_KEY, APP_ID);

		assertThat(verifier.isAuthentic("KakaoAK " + ADMIN_KEY, "999")).isFalse();
		assertThat(verifier.isAuthentic("KakaoAK " + ADMIN_KEY, null)).isFalse();
	}

	@Test
	@DisplayName("앱 ID를 정하지 않았으면 키만 본다")
	void appIdOptional() {
		KakaoUnlinkVerifier verifier = new KakaoUnlinkVerifier(ADMIN_KEY, "");

		assertThat(verifier.isAuthentic("KakaoAK " + ADMIN_KEY, "999")).isTrue();
	}

	@Test
	@DisplayName("어드민 키를 설정하지 않았으면 기능이 꺼진 것이라 무엇이 와도 거절한다")
	void disabledWithoutKey() {
		KakaoUnlinkVerifier verifier = new KakaoUnlinkVerifier("", APP_ID);

		assertThat(verifier.isEnabled()).isFalse();
		assertThat(verifier.isAuthentic("KakaoAK ", APP_ID)).isFalse();
		assertThat(verifier.isAuthentic("KakaoAK", APP_ID)).isFalse();
		assertThat(verifier.isAuthentic(null, APP_ID)).isFalse();
	}
}
