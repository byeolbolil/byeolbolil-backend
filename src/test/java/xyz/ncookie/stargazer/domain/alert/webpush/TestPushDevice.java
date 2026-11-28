package xyz.ncookie.stargazer.domain.alert.webpush;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

import org.springframework.mock.http.client.MockClientHttpRequest;

/**
 * 통합 테스트의 가짜 브라우저. 구독 키를 갖고 있어서 서버가 푸시 서비스로 보낸 본문을 풀어 볼 수 있다.
 * 키 쌍은 테스트에서만 쓰려고 만든 P-256 값이다.
 */
public record TestPushDevice(String endpoint) {

	public static final String P256DH =
		"BKVrFODU5O8JZke-y1GYr2YndDkiKfgpClYhKUUjMqEhn19Utm3B97Y2AU5pPhB_q9yDlK_JYYyr5ITU2eYBnoY";
	private static final String PRIVATE_KEY = "x7v5x9r66pz48eI38s4FXIvji3NVhJy-xuaPvJgnQkc";
	public static final String AUTH = "BTBZMqHH6r4Tts7J_aSIgg";

	/** PUT /api/v1/push/subscriptions의 본문 */
	public String subscriptionJson() {
		return """
			{ "endpoint": "%s", "keys": { "p256dh": "%s", "auth": "%s" } }
			""".formatted(endpoint, P256DH, AUTH);
	}

	/** 푸시 서비스가 받은 요청의 본문을 풀어 서비스 워커가 받을 JSON을 돌려준다 */
	public String read(MockClientHttpRequest request) {
		byte[] plain = WebPushDecryption.decrypt(request.getBodyAsBytes(),
			Base64.getUrlDecoder().decode(P256DH),
			Base64.getUrlDecoder().decode(PRIVATE_KEY),
			Base64.getUrlDecoder().decode(AUTH));
		return new String(plain, StandardCharsets.UTF_8);
	}
}
