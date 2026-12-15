package xyz.ncookie.stargazer.global.security.oauth;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Base64;

import javax.crypto.Cipher;
import javax.crypto.Mac;
import javax.crypto.spec.IvParameterSpec;
import javax.crypto.spec.SecretKeySpec;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import xyz.ncookie.stargazer.global.security.oauth.NaverUnlinkVerifier.Result;
import xyz.ncookie.stargazer.global.security.oauth.NaverUnlinkVerifier.Status;

/**
 * 네이버 연결 끊기 알림의 서명 검증과 식별자 복호화. 테스트 쪽에서 javax.crypto로 직접 암호화하고 서명해
 * 검증기와 따로 계산한 값으로 맞춰 본다(네이버 로그인 개발가이드 4.4.2, 4.4.3).
 */
class NaverUnlinkVerifierTest {

	private static final String CLIENT_ID = "naver-client";
	private static final String CLIENT_SECRET = "naver-secret-1234";
	private static final String UNIQUE_ID = "AbCdEf123_naver-unique";
	private static final Instant NOW = Instant.parse("2026-12-15T03:00:00Z");

	private final NaverUnlinkVerifier verifier =
		new NaverUnlinkVerifier(CLIENT_ID, CLIENT_SECRET, Clock.fixed(NOW, ZoneOffset.UTC));

	@Test
	@DisplayName("제대로 서명한 요청이면 암호문을 풀어 이용자 식별자를 돌려준다")
	void verifiesAndDecrypts() throws Exception {
		Request request = Request.signed(UNIQUE_ID, NOW.getEpochSecond());

		Result result = verifier.verify(CLIENT_ID, request.encryptUniqueId, request.timestamp, request.signature);

		assertThat(result.status()).isEqualTo(Status.VERIFIED);
		assertThat(result.uniqueId()).isEqualTo(UNIQUE_ID);
	}

	@Test
	@DisplayName("표준 Base64(+, /, = 채움)로 온 암호문도 푼다. 예제의 commons-codec decodeBase64처럼 받는다")
	void decryptsStandardBase64() throws Exception {
		byte[] raw = encrypt(UNIQUE_ID);
		String standard = Base64.getEncoder().encodeToString(raw);

		assertThat(NaverUnlinkVerifier.doDecryptWithPkcs5(standard, key())).isEqualTo(UNIQUE_ID);
	}

	@Test
	@DisplayName("서명이 한 글자라도 다르면 403이다")
	void tamperedSignature() throws Exception {
		Request request = Request.signed(UNIQUE_ID, NOW.getEpochSecond());
		char last = request.signature.charAt(request.signature.length() - 1);
		String tampered = request.signature.substring(0, request.signature.length() - 1) + (last == 'A' ? 'B' : 'A');

		assertThat(verifier.verify(CLIENT_ID, request.encryptUniqueId, request.timestamp, tampered).status())
			.isEqualTo(Status.FORBIDDEN);
	}

	@Test
	@DisplayName("서명한 뒤 암호문을 바꿔치면 서명이 맞지 않아 403이다")
	void swappedCipherText() throws Exception {
		Request request = Request.signed(UNIQUE_ID, NOW.getEpochSecond());
		Request other = Request.signed("someone-else", NOW.getEpochSecond());

		assertThat(verifier.verify(CLIENT_ID, other.encryptUniqueId, request.timestamp, request.signature).status())
			.isEqualTo(Status.FORBIDDEN);
	}

	@Test
	@DisplayName("시각이 5분보다 멀면 서명이 맞아도 403이고, 5분 안이면 받는다")
	void staleTimestamp() throws Exception {
		long now = NOW.getEpochSecond();
		Request stale = Request.signed(UNIQUE_ID, now - 301);
		Request future = Request.signed(UNIQUE_ID, now + 301);
		Request edge = Request.signed(UNIQUE_ID, now - 300);

		assertThat(verifier.verify(CLIENT_ID, stale.encryptUniqueId, stale.timestamp, stale.signature).status())
			.isEqualTo(Status.FORBIDDEN);
		assertThat(verifier.verify(CLIENT_ID, future.encryptUniqueId, future.timestamp, future.signature).status())
			.isEqualTo(Status.FORBIDDEN);
		assertThat(verifier.verify(CLIENT_ID, edge.encryptUniqueId, edge.timestamp, edge.signature).status())
			.isEqualTo(Status.VERIFIED);
	}

	@Test
	@DisplayName("다른 앱의 client id면 403이다")
	void wrongClientId() throws Exception {
		Request request = Request.signed(UNIQUE_ID, NOW.getEpochSecond());

		assertThat(verifier.verify("other-client", request.encryptUniqueId, request.timestamp, request.signature)
			.status()).isEqualTo(Status.FORBIDDEN);
	}

	@Test
	@DisplayName("값이 빠졌거나 timestamp가 숫자가 아니거나 암호문을 풀 수 없으면 400이다")
	void badRequest() throws Exception {
		Request request = Request.signed(UNIQUE_ID, NOW.getEpochSecond());
		String notBase64 = "!!!";
		String notBase64Signature = sign(CLIENT_ID, notBase64, request.timestamp);

		assertThat(verifier.verify(CLIENT_ID, null, request.timestamp, request.signature).status())
			.isEqualTo(Status.BAD_REQUEST);
		assertThat(verifier.verify(CLIENT_ID, request.encryptUniqueId, request.timestamp, "").status())
			.isEqualTo(Status.BAD_REQUEST);
		assertThat(verifier.verify(CLIENT_ID, request.encryptUniqueId, "yesterday", request.signature).status())
			.isEqualTo(Status.BAD_REQUEST);
		assertThat(verifier.verify(CLIENT_ID, notBase64, request.timestamp, notBase64Signature).status())
			.isEqualTo(Status.BAD_REQUEST);
	}

	@Test
	@DisplayName("키는 client secret의 MD5 16바이트다")
	void keyIsMd5OfSecret() throws Exception {
		assertThat(NaverUnlinkVerifier.generateKey(CLIENT_SECRET)).isEqualTo(key());
	}

	private record Request(String encryptUniqueId, String timestamp, String signature) {

		static Request signed(String uniqueId, long epochSeconds) throws Exception {
			String encrypted = Base64.getUrlEncoder().withoutPadding().encodeToString(encrypt(uniqueId));
			String timestamp = Long.toString(epochSeconds);
			return new Request(encrypted, timestamp, sign(CLIENT_ID, encrypted, timestamp));
		}
	}

	/** base64에 들어갈 iv + AES128/CBC/PKCS5Padding 암호문 */
	private static byte[] encrypt(String plainText) throws Exception {
		byte[] iv = new byte[16];
		new SecureRandom().nextBytes(iv);
		Cipher cipher = Cipher.getInstance("AES/CBC/PKCS5Padding");
		cipher.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(key(), "AES"), new IvParameterSpec(iv));
		byte[] encrypted = cipher.doFinal(plainText.getBytes(StandardCharsets.UTF_8));
		byte[] withIv = new byte[iv.length + encrypted.length];
		System.arraycopy(iv, 0, withIv, 0, iv.length);
		System.arraycopy(encrypted, 0, withIv, iv.length, encrypted.length);
		return withIv;
	}

	private static String sign(String clientId, String encryptUniqueId, String timestamp) throws Exception {
		String base = "clientId=" + clientId + "&encryptUniqueId=" + encryptUniqueId + "&timestamp=" + timestamp;
		Mac mac = Mac.getInstance("HmacSHA256");
		mac.init(new SecretKeySpec(key(), "HmacSHA256"));
		return Base64.getUrlEncoder().withoutPadding()
			.encodeToString(mac.doFinal(base.getBytes(StandardCharsets.UTF_8)));
	}

	private static byte[] key() throws Exception {
		return MessageDigest.getInstance("MD5").digest(CLIENT_SECRET.getBytes(StandardCharsets.UTF_8));
	}
}
