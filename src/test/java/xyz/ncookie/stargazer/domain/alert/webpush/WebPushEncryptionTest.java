package xyz.ncookie.stargazer.domain.alert.webpush;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.util.Arrays;
import java.util.Base64;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * RFC 8291 부록 A "Intermediate Values for Encryption"의 값으로 암호화를 검증한다.
 * https://www.rfc-editor.org/rfc/rfc8291#appendix-A
 */
class WebPushEncryptionTest {

	private static final String PLAINTEXT = "When I grow up, I want to be a watermelon";
	private static final String AS_PUBLIC =
		"BP4z9KsN6nGRTbVYI_c7VJSPQTBtkgcy27mlmlMoZIIgDll6e3vCYLocInmYWAmS6TlzAC8wEqKK6PBru3jl7A8";
	private static final String AS_PRIVATE = "yfWPiYE-n46HLnH0KqZOF1fJJU3MYrct3AELtAQ-oRw";
	private static final String UA_PUBLIC =
		"BCVxsr7N_eNgVRqvHtD0zTZsEc6-VV-JvLexhqUzORcxaOzi6-AYWXvTBHm4bjyPjs7Vd8pZGH6SRpkNtoIAiw4";
	private static final String UA_PRIVATE = "q1dXpw3UpT5VOmu_cf_v6ih07Aems3njxI-JWgLcM94";
	private static final String SALT = "DGv6ra1nlYgDCS1FRnbzlw";
	private static final String AUTH_SECRET = "BTBZMqHH6r4Tts7J_aSIgg";

	private static final String HEADER =
		"DGv6ra1nlYgDCS1FRnbzlwAAEABBBP4z9KsN6nGRTbVYI_c7VJSPQTBtkgcy27mlmlMoZIIgDll6e3vCYLocInmYWAmS6TlzAC8wEqKK6PBru3jl7A8";
	private static final String CIPHERTEXT =
		"8pfeW0KbunFT06SuDKoJH9Ql87S1QUrdirN6GcG7sFz1y1sqLgVi1VhjVkHsUoEsbI_0LpXMuGvnzQ";

	@Test
	@DisplayName("RFC 8291 부록 A의 키와 salt로 암호화하면 부록의 머리와 암호문이 나온다")
	void matchesRfc8291AppendixA() {
		KeyPair asKeys = new KeyPair(P256.publicKey(decode(AS_PUBLIC)), P256.privateKey(decode(AS_PRIVATE)));

		byte[] message = WebPushEncryption.encrypt(
			PLAINTEXT.getBytes(StandardCharsets.UTF_8), decode(UA_PUBLIC), decode(AUTH_SECRET), asKeys, decode(SALT));

		byte[] header = decode(HEADER);
		assertThat(header).hasSize(86);
		assertThat(Arrays.copyOfRange(message, 0, header.length)).isEqualTo(header);
		assertThat(Arrays.copyOfRange(message, header.length, message.length)).isEqualTo(decode(CIPHERTEXT));
	}

	@Test
	@DisplayName("HKDF 중간값도 부록과 같다: IKM, CEK, NONCE")
	void intermediateValues() throws Exception {
		byte[] ecdhSecret = decode("kyrL1jIIOHEzg3sM2ZWRHDRB62YACZhhSlknJ672kSs");
		byte[] keyInfo = decode("V2ViUHVzaDogaW5mbwAEJXGyvs3942BVGq8e0PTNNmwRzr5VX4m8t7GGpTM5FzFo7OLr4BhZe9MEebhuPI-OztV3"
			+ "ylkYfpJGmQ22ggCLDgT-M_SrDepxkU21WCP3O1SUj0EwbZIHMtu5pZpTKGSCIA5Zent7wmC6HCJ5mFgJkuk5cwAvMBKiiujwa7t45ewP");

		byte[] ikm = WebPushEncryption.hkdf(decode(AUTH_SECRET), ecdhSecret, keyInfo, 32);
		assertThat(ikm).isEqualTo(decode("S4lYMb_L0FxCeq0WhDx813KgSYqU26kOyzWUdsXYyrg"));
		assertThat(WebPushEncryption.hkdf(decode(SALT), ikm,
			"Content-Encoding: aes128gcm\0".getBytes(StandardCharsets.US_ASCII), 16))
			.isEqualTo(decode("oIhVW04MRdy2XN9CiKLxTg"));
		assertThat(WebPushEncryption.hkdf(decode(SALT), ikm,
			"Content-Encoding: nonce\0".getBytes(StandardCharsets.US_ASCII), 12))
			.isEqualTo(decode("4h_95klXJ5E_qnoN"));
	}

	@Test
	@DisplayName("키와 salt를 새로 만들어 암호화해도 받는 쪽의 비밀키로 풀면 원문이 나온다")
	void roundTripsWithFreshKeys() {
		byte[] message = WebPushEncryption.encrypt(
			"{\"title\":\"오늘 밤 별 보기 좋아요\"}".getBytes(StandardCharsets.UTF_8), decode(UA_PUBLIC), decode(AUTH_SECRET));

		byte[] plain = WebPushDecryption.decrypt(message, decode(UA_PUBLIC), decode(UA_PRIVATE), decode(AUTH_SECRET));

		assertThat(new String(plain, StandardCharsets.UTF_8)).isEqualTo("{\"title\":\"오늘 밤 별 보기 좋아요\"}");
	}

	@Test
	@DisplayName("레코드 하나에 들어가지 않는 본문은 받지 않는다")
	void rejectsOversizedPlaintext() {
		byte[] tooLong = new byte[WebPushEncryption.MAX_PLAINTEXT + 1];

		assertThatThrownBy(() -> WebPushEncryption.encrypt(tooLong, decode(UA_PUBLIC), decode(AUTH_SECRET)))
			.isInstanceOf(IllegalArgumentException.class);
	}

	@Test
	@DisplayName("곡선 위에 있지 않은 공개키는 받지 않는다")
	void rejectsPointOffCurve() {
		byte[] broken = decode(UA_PUBLIC);
		broken[64] ^= 0x01;

		assertThatThrownBy(() -> P256.publicKey(broken)).isInstanceOf(IllegalArgumentException.class);
	}

	private static byte[] decode(String base64url) {
		return Base64.getUrlDecoder().decode(base64url);
	}
}
