package xyz.ncookie.stargazer.domain.alert.webpush;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.time.Instant;
import java.util.Base64;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jws;
import io.jsonwebtoken.Jwts;

/**
 * VAPID 머리(RFC 8292). 서명은 매번 달라지므로 RFC의 예시 문자열 대신 공개키로 서명을 확인하고 내용을 본다.
 * 키는 테스트 프로필(application-test.yml)의 것과 같은 테스트 전용 값이다.
 */
class VapidTest {

	static final String PUBLIC_KEY =
		"BDaFzzJ0iulXEi7ADj4bfzX2wNVniLr-v5qZv3gR3B41czBa_3UFjETDDnyqiexryMuMI6RoAtdDYlsU6bje-wI";
	static final String PRIVATE_KEY = "ih0ZnpSEZJ-D7sFD6y1e2UHNMYIb2khY9ChnoiUhHQE";

	@Test
	@DisplayName("vapid t=JWT, k=공개키 모양이고, JWT는 그 공개키로 검증되며 aud, exp, sub를 싣는다")
	void authorizationHeader() {
		Vapid vapid = new Vapid(PUBLIC_KEY, PRIVATE_KEY, "mailto:contact@byeolbolil.com");
		Instant now = Instant.now();

		String header = vapid.authorization(URI.create("https://fcm.googleapis.com/fcm/send/abc:def"), now);

		assertThat(header).startsWith("vapid t=").endsWith(", k=" + PUBLIC_KEY);
		String token = header.substring("vapid t=".length(), header.indexOf(", k="));
		Jws<Claims> jws = Jwts.parserBuilder()
			.setSigningKey(P256.publicKey(Base64.getUrlDecoder().decode(PUBLIC_KEY)))
			.build()
			.parseClaimsJws(token);
		assertThat(jws.getHeader().getAlgorithm()).isEqualTo("ES256");
		assertThat(jws.getHeader().getType()).isEqualTo("JWT");
		assertThat(jws.getBody().getAudience()).isEqualTo("https://fcm.googleapis.com");
		assertThat(jws.getBody().getSubject()).isEqualTo("mailto:contact@byeolbolil.com");
		assertThat(jws.getBody().getExpiration().toInstant().getEpochSecond())
			.isEqualTo(now.plus(Vapid.TOKEN_LIFETIME).getEpochSecond());
		// RFC 7518 3.4절: ES256 서명은 DER이 아니라 R || S 64바이트다
		assertThat(Base64.getUrlDecoder().decode(token.substring(token.lastIndexOf('.') + 1))).hasSize(64);
	}

	@Test
	@DisplayName("aud는 경로를 뺀 origin이고, 기본이 아닌 포트는 남긴다")
	void audience() {
		assertThat(Vapid.audienceOf(URI.create("https://web.push.apple.com/QGuQ"))).isEqualTo("https://web.push.apple.com");
		assertThat(Vapid.audienceOf(URI.create("https://push.example.net:8443/x"))).isEqualTo("https://push.example.net:8443");
	}
}
