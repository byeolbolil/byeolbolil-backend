package xyz.ncookie.stargazer.global.security.oauth;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * 카카오 연결 해제 웹훅이 정말 카카오가 보낸 것인지 본다.
 * 카카오는 {@code Authorization: KakaoAK ${PRIMARY_ADMIN_KEY}} 헤더에 앱의 대표 어드민 키를 실어 보낸다
 * (https://developers.kakao.com/docs/latest/ko/kakaologin/callback "연결 해제 웹훅 > 요청 > 헤더").
 * 어드민 키가 비어 있으면 기능이 꺼진 것으로 보고 모든 요청을 거절한다.
 * 앱 ID를 설정해 두면 본문의 app_id도 같아야 한다. 비어 있으면 앱 ID는 보지 않는다.
 */
@Component
public class KakaoUnlinkVerifier {

	static final String SCHEME = "KakaoAK ";

	private final byte[] expectedHeader;
	private final String appId;

	public KakaoUnlinkVerifier(
		@Value("${provider-unlink.kakao.admin-key:}") String adminKey,
		@Value("${provider-unlink.kakao.app-id:}") String appId
	) {
		this.expectedHeader = (adminKey == null || adminKey.isBlank())
			? null
			: (SCHEME + adminKey.strip()).getBytes(StandardCharsets.UTF_8);
		this.appId = (appId == null || appId.isBlank()) ? null : appId.strip();
	}

	public boolean isEnabled() {
		return expectedHeader != null;
	}

	/** 어드민 키가 맞고, 앱 ID를 정해 두었다면 그것도 맞으면 true. 키는 걸린 시간으로 새지 않게 비교한다 */
	public boolean isAuthentic(String authorization, String requestAppId) {
		if (expectedHeader == null || authorization == null) {
			return false;
		}
		boolean keyMatches = MessageDigest.isEqual(expectedHeader, authorization.strip().getBytes(StandardCharsets.UTF_8));
		return keyMatches && (appId == null || appId.equals(requestAppId));
	}
}
