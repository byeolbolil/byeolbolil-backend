package xyz.ncookie.stargazer.global.security.oauth;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.Base64;

import javax.crypto.Cipher;
import javax.crypto.Mac;
import javax.crypto.spec.IvParameterSpec;
import javax.crypto.spec.SecretKeySpec;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.stereotype.Component;

/**
 * 네이버 로그인 연결 끊기 알림을 검증하고 이용자 식별자를 푼다. 규격은 네이버 로그인 개발가이드 4.4
 * "네이버 로그인 연결 끊기 알림 받기"를 따른다
 * (https://github.com/naver/naver-openapi-guide/blob/master/ko/login/devguide/devguide.md#44-네이버-로그인-연결-끊기-알림-받기).
 *
 * 응답 코드는 같은 절의 "응답 HTTP Status Code" 표에서 고른다. 값이 빠졌거나 형식이 틀리면 400(잘못된 요청),
 * 우리 앱의 요청이 아니거나 서명이 맞지 않거나 시각이 너무 멀면 403(권한이 없는 접근)이다.
 */
@Component
public class NaverUnlinkVerifier {

	/**
	 * 요청의 timestamp와 우리 시계가 이만큼까지 달라도 받는다. 가이드는 허용 범위를 정하지 않았다. 같은 요청을 오래 뒤에
	 * 다시 보내는 것을 막으면서, 네이버가 실패한 요청을 다시 보내지 않으니 시계가 조금 어긋난 정도로는 놓치지 않게 고른
	 * 정책값이다(docs/decisions.md 2026-12-15 "제공자에서 연결을 끊으면 30일 뒤에 지운다").
	 */
	static final Duration TIMESTAMP_TOLERANCE = Duration.ofMinutes(5);

	// 가이드 4.4.2와 4.4.3의 예제 코드에 있는 이름과 값이다
	private static final int BLOCK_SIZE = 16;
	private static final String ALGORITHM_AES_CBC_PKCS5 = "AES/CBC/PKCS5Padding";
	private static final String ALGORITHM_AES = "AES";
	private static final String ALGORITHM_HS256 = "HmacSHA256";
	private static final String BASE_STRING_FORMAT = "clientId=%s&encryptUniqueId=%s&timestamp=%s";

	private final String clientId;
	private final byte[] key;
	private final Clock clock;

	@Autowired
	public NaverUnlinkVerifier(ClientRegistrationRepository clientRegistrationRepository, Clock clock) {
		this(clientRegistrationRepository.findByRegistrationId("naver"), clock);
	}

	private NaverUnlinkVerifier(ClientRegistration naver, Clock clock) {
		this(naver.getClientId(), naver.getClientSecret(), clock);
	}

	NaverUnlinkVerifier(String clientId, String clientSecret, Clock clock) {
		this.clientId = clientId;
		this.key = generateKey(clientSecret);
		this.clock = clock;
	}

	public enum Status {
		/** 검증을 마쳤고 이용자 식별자를 풀었다 */
		VERIFIED,
		/** 값이 빠졌거나 형식이 틀렸다(400) */
		BAD_REQUEST,
		/** 우리 앱의 요청이 아니거나 서명이 틀렸거나 시각이 허용 범위 밖이다(403) */
		FORBIDDEN
	}

	/** VERIFIED일 때만 uniqueId가 있다 */
	public record Result(Status status, String uniqueId) {

		static Result rejected(Status status) {
			return new Result(status, null);
		}
	}

	public Result verify(String requestClientId, String encryptUniqueId, String timestamp, String signature) {
		if (isBlank(requestClientId) || isBlank(encryptUniqueId) || isBlank(timestamp) || isBlank(signature)) {
			return Result.rejected(Status.BAD_REQUEST);
		}
		long epochSeconds;
		try {
			epochSeconds = Long.parseLong(timestamp);
		} catch (NumberFormatException e) {
			return Result.rejected(Status.BAD_REQUEST);
		}
		if (!clientId.equals(requestClientId)) {
			return Result.rejected(Status.FORBIDDEN);
		}

		// 4.4.3 "HMAC 서명 검증 예제": 우리 client id와 받은 두 값으로 원문을 만들고 서명을 다시 계산해 받은 값과 견준다
		String baseString = String.format(BASE_STRING_FORMAT, clientId, encryptUniqueId, timestamp);
		byte[] expected = generateMac(baseString, key).getBytes(StandardCharsets.UTF_8);
		if (!MessageDigest.isEqual(expected, signature.getBytes(StandardCharsets.UTF_8))) {
			return Result.rejected(Status.FORBIDDEN);
		}

		Instant sentAt = Instant.ofEpochSecond(epochSeconds);
		Instant now = clock.instant();
		if (sentAt.isBefore(now.minus(TIMESTAMP_TOLERANCE)) || sentAt.isAfter(now.plus(TIMESTAMP_TOLERANCE))) {
			return Result.rejected(Status.FORBIDDEN);
		}

		try {
			String uniqueId = doDecryptWithPkcs5(encryptUniqueId, key);
			return isBlank(uniqueId) ? Result.rejected(Status.BAD_REQUEST) : new Result(Status.VERIFIED, uniqueId);
		} catch (GeneralSecurityException | IllegalArgumentException e) {
			return Result.rejected(Status.BAD_REQUEST);
		}
	}

	/**
	 * 4.4.2 "암호화 키 생성 예제"와 4.4.3 "시크릿 키 생성 예제": md5(client secret)의 앞 16바이트.
	 * MD5 결과가 16바이트라 결국 전부다. 예제는 플랫폼 기본 문자셋으로 바이트를 얻는데, client secret은 ASCII라 UTF-8과 같다.
	 */
	static byte[] generateKey(String clientSecret) {
		try {
			MessageDigest md = MessageDigest.getInstance("MD5");
			md.update(clientSecret.getBytes(StandardCharsets.UTF_8));
			return Arrays.copyOfRange(md.digest(), 0, BLOCK_SIZE);
		} catch (GeneralSecurityException e) {
			throw new IllegalStateException(e);
		}
	}

	/** 4.4.3 "HMAC 서명 검증 예제"의 generateMac. 결과는 URL-safe Base64이고 '=' 채움이 없다(commons-codec encodeBase64URLSafeString) */
	static String generateMac(String signatureBaseString, byte[] key) {
		try {
			Mac mac = Mac.getInstance(ALGORITHM_HS256);
			mac.init(new SecretKeySpec(key, ALGORITHM_HS256));
			byte[] hash = mac.doFinal(signatureBaseString.getBytes(StandardCharsets.UTF_8));
			return Base64.getUrlEncoder().withoutPadding().encodeToString(hash);
		} catch (GeneralSecurityException e) {
			throw new IllegalStateException(e);
		}
	}

	/**
	 * 4.4.2 "암호화 처리 예제"의 doDecryptWithPkcs5. 값은 base64(iv 16바이트 + AES128/CBC/PKCS5Padding 암호문)다.
	 * 예제의 commons-codec decodeBase64는 표준과 URL-safe 알파벳을 모두 받고 채움이 없어도 되므로 같은 너그러움으로 푼다.
	 */
	static String doDecryptWithPkcs5(String encrypted, byte[] aesKey) throws GeneralSecurityException {
		byte[] encryptedWithIv = decodeBase64(encrypted);
		if (encryptedWithIv.length <= BLOCK_SIZE) {
			throw new IllegalArgumentException("암호문이 IV보다 짧다");
		}
		byte[] iv = Arrays.copyOfRange(encryptedWithIv, 0, BLOCK_SIZE);
		byte[] encryptedUniqueId = Arrays.copyOfRange(encryptedWithIv, BLOCK_SIZE, encryptedWithIv.length);

		Cipher cipher = Cipher.getInstance(ALGORITHM_AES_CBC_PKCS5);
		cipher.init(Cipher.DECRYPT_MODE, new SecretKeySpec(aesKey, ALGORITHM_AES), new IvParameterSpec(iv));
		return new String(cipher.doFinal(encryptedUniqueId), StandardCharsets.UTF_8);
	}

	private static byte[] decodeBase64(String value) {
		String urlSafe = value.strip().replace('+', '-').replace('/', '_');
		int end = urlSafe.length();
		while (end > 0 && urlSafe.charAt(end - 1) == '=') {
			end--;
		}
		return Base64.getUrlDecoder().decode(urlSafe.substring(0, end));
	}

	private static boolean isBlank(String value) {
		return value == null || value.isBlank();
	}
}
