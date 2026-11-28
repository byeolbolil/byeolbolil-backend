package xyz.ncookie.stargazer.domain.alert.webpush;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.interfaces.ECPublicKey;
import java.util.Arrays;

import javax.crypto.Cipher;
import javax.crypto.KeyAgreement;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

/**
 * 브라우저 쪽에서 하는 일을 테스트에서 흉내 낸다. 서버가 보낸 aes128gcm 본문을 구독의 비밀키로 푼다(RFC 8291 3.4절의 역).
 */
public final class WebPushDecryption {

	private WebPushDecryption() {
	}

	public static byte[] decrypt(byte[] message, byte[] uaPublic, byte[] uaPrivate, byte[] authSecret) {
		try {
			ByteBuffer buffer = ByteBuffer.wrap(message);
			byte[] salt = new byte[16];
			buffer.get(salt);
			buffer.getInt();
			byte[] asPublic = new byte[buffer.get()];
			buffer.get(asPublic);
			byte[] ciphertext = new byte[buffer.remaining()];
			buffer.get(ciphertext);

			ECPublicKey asKey = P256.publicKey(asPublic);
			KeyAgreement agreement = KeyAgreement.getInstance("ECDH");
			agreement.init(P256.privateKey(uaPrivate));
			agreement.doPhase(asKey, true);
			byte[] ecdhSecret = agreement.generateSecret();

			byte[] prefix = "WebPush: info\0".getBytes(StandardCharsets.US_ASCII);
			byte[] keyInfo = ByteBuffer.allocate(prefix.length + 130).put(prefix).put(uaPublic).put(asPublic).array();
			byte[] ikm = WebPushEncryption.hkdf(authSecret, ecdhSecret, keyInfo, 32);
			byte[] cek = WebPushEncryption.hkdf(salt, ikm, "Content-Encoding: aes128gcm\0".getBytes(StandardCharsets.US_ASCII), 16);
			byte[] nonce = WebPushEncryption.hkdf(salt, ikm, "Content-Encoding: nonce\0".getBytes(StandardCharsets.US_ASCII), 12);

			Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
			cipher.init(Cipher.DECRYPT_MODE, new SecretKeySpec(cek, "AES"), new GCMParameterSpec(128, nonce));
			byte[] padded = cipher.doFinal(ciphertext);
			int end = padded.length - 1;
			while (end >= 0 && padded[end] == 0) {
				end--;
			}
			if (end < 0 || padded[end] != 0x02) {
				throw new IllegalStateException("마지막 레코드 표시가 없습니다");
			}
			return Arrays.copyOf(padded, end);
		} catch (Exception e) {
			throw new IllegalStateException("Web Push 본문을 풀지 못했습니다", e);
		}
	}
}
