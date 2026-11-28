package xyz.ncookie.stargazer.domain.alert.webpush;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.SecureRandom;
import java.security.interfaces.ECPublicKey;
import java.util.Arrays;

import javax.crypto.Cipher;
import javax.crypto.KeyAgreement;
import javax.crypto.Mac;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

/**
 * Web Push 본문 암호화. RFC 8291 "Message Encryption for Web Push"와 그 바탕인 RFC 8188(aes128gcm)을 그대로 따른다.
 *
 * 메시지마다 새 키 쌍(as)과 salt를 만들고, 받는 브라우저의 공개키(ua_public)와 ECDH로 비밀을 나눈 뒤
 * auth 비밀로 HKDF를 돌려 내용 키와 nonce를 얻는다. 결과는 레코드 하나짜리 aes128gcm 본문이다.
 * 라이브러리를 쓰지 않은 이유는 docs/decisions.md 2026-11-27 "좋은 밤 알림"에 있다.
 */
public final class WebPushEncryption {

	/** RFC 8188 2.1절의 레코드 크기. 본문이 레코드 하나에 들어가야 하므로 평문 한도를 정한다 */
	static final int RECORD_SIZE = 4096;
	private static final int TAG_LENGTH = 16;
	private static final int SALT_LENGTH = 16;
	/** 레코드 크기에서 태그(16)와 마지막 레코드 표시(1)를 뺀 만큼이 평문으로 들어간다 */
	public static final int MAX_PLAINTEXT = RECORD_SIZE - TAG_LENGTH - 1;

	private static final byte[] KEY_INFO_PREFIX = "WebPush: info\0".getBytes(StandardCharsets.US_ASCII);
	private static final byte[] CEK_INFO = "Content-Encoding: aes128gcm\0".getBytes(StandardCharsets.US_ASCII);
	private static final byte[] NONCE_INFO = "Content-Encoding: nonce\0".getBytes(StandardCharsets.US_ASCII);
	private static final SecureRandom RANDOM = new SecureRandom();

	private WebPushEncryption() {
	}

	/**
	 * @param uaPublic   구독의 p256dh(65바이트)
	 * @param authSecret 구독의 auth(16바이트)
	 */
	public static byte[] encrypt(byte[] plaintext, byte[] uaPublic, byte[] authSecret) {
		byte[] salt = new byte[SALT_LENGTH];
		RANDOM.nextBytes(salt);
		return encrypt(plaintext, uaPublic, authSecret, newKeyPair(), salt);
	}

	/** 키 쌍과 salt를 정해 두고 암호화한다. RFC 8291 부록 A의 예시 값으로 검증할 때 쓴다 */
	static byte[] encrypt(byte[] plaintext, byte[] uaPublic, byte[] authSecret, KeyPair asKeys, byte[] salt) {
		if (plaintext.length > MAX_PLAINTEXT) {
			throw new IllegalArgumentException("Web Push 본문은 " + MAX_PLAINTEXT + "바이트를 넘을 수 없습니다");
		}
		try {
			ECPublicKey uaKey = P256.publicKey(uaPublic);
			byte[] asPublic = P256.uncompressed((ECPublicKey) asKeys.getPublic());

			KeyAgreement agreement = KeyAgreement.getInstance("ECDH");
			agreement.init(asKeys.getPrivate());
			agreement.doPhase(uaKey, true);
			byte[] ecdhSecret = agreement.generateSecret();

			// RFC 8291 3.4절: IKM = HKDF(auth_secret, ecdh_secret, "WebPush: info" || 0x00 || ua_public || as_public, 32)
			byte[] keyInfo = concat(KEY_INFO_PREFIX, uaPublic, asPublic);
			byte[] ikm = hkdf(authSecret, ecdhSecret, keyInfo, 32);

			// RFC 8188 2.2절, 2.3절
			byte[] cek = hkdf(salt, ikm, CEK_INFO, 16);
			byte[] nonce = hkdf(salt, ikm, NONCE_INFO, 12);

			Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
			cipher.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(cek, "AES"), new GCMParameterSpec(TAG_LENGTH * 8, nonce));
			// 마지막 레코드라는 표시 0x02를 붙이고 더 채우지 않는다
			byte[] padded = Arrays.copyOf(plaintext, plaintext.length + 1);
			padded[plaintext.length] = 0x02;
			byte[] ciphertext = cipher.doFinal(padded);

			// 머리: salt(16) || rs(4) || idlen(1) || keyid(as_public)
			return ByteBuffer.allocate(SALT_LENGTH + 4 + 1 + asPublic.length + ciphertext.length)
				.put(salt)
				.putInt(RECORD_SIZE)
				.put((byte) asPublic.length)
				.put(asPublic)
				.put(ciphertext)
				.array();
		} catch (GeneralSecurityException e) {
			throw new IllegalStateException("Web Push 본문을 암호화하지 못했습니다", e);
		}
	}

	/** HKDF-SHA256에서 길이가 해시 하나(32바이트) 이하인 경우. RFC 5869 */
	static byte[] hkdf(byte[] salt, byte[] ikm, byte[] info, int length) throws GeneralSecurityException {
		byte[] prk = hmac(salt, ikm);
		return Arrays.copyOf(hmac(prk, concat(info, new byte[] {0x01})), length);
	}

	private static byte[] hmac(byte[] key, byte[] data) throws GeneralSecurityException {
		Mac mac = Mac.getInstance("HmacSHA256");
		mac.init(new SecretKeySpec(key, "HmacSHA256"));
		return mac.doFinal(data);
	}

	private static KeyPair newKeyPair() {
		try {
			KeyPairGenerator generator = KeyPairGenerator.getInstance("EC");
			generator.initialize(P256.params());
			return generator.generateKeyPair();
		} catch (GeneralSecurityException e) {
			throw new IllegalStateException("P-256 키 쌍을 만들지 못했습니다", e);
		}
	}

	private static byte[] concat(byte[]... parts) {
		int length = 0;
		for (byte[] part : parts) {
			length += part.length;
		}
		ByteBuffer buffer = ByteBuffer.allocate(length);
		for (byte[] part : parts) {
			buffer.put(part);
		}
		return buffer.array();
	}
}
