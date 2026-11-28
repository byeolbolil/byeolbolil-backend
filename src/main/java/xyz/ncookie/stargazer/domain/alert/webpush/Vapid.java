package xyz.ncookie.stargazer.domain.alert.webpush;

import java.net.URI;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;

import java.security.interfaces.ECPrivateKey;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;

/**
 * 푸시 서비스에 이 서버를 밝히는 VAPID 머리. RFC 8292.
 *
 * {@code Authorization: vapid t=<JWT>, k=<공개키>}를 만든다. JWT는 ES256으로 서명하고 aud에 푸시 서비스의 origin,
 * exp에 만료 시각, sub에 연락처를 싣는다.
 */
public final class Vapid {

	/** RFC 8292 2절은 exp를 24시간 안으로 두라고 한다. 시계가 어긋난 푸시 서비스에도 걸리지 않게 절반으로 둔 정책값이다 */
	static final Duration TOKEN_LIFETIME = Duration.ofHours(12);

	private final byte[] publicKey;
	private final ECPrivateKey privateKey;
	private final String subject;

	/**
	 * @param publicKey  base64url로 적은 65바이트 공개키
	 * @param privateKey base64url로 적은 32바이트 비밀키
	 * @param subject    mailto: 나 https: 로 시작하는 연락처
	 */
	public Vapid(String publicKey, String privateKey, String subject) {
		this.publicKey = Base64.getUrlDecoder().decode(publicKey.strip());
		P256.publicKey(this.publicKey);
		this.privateKey = P256.privateKey(Base64.getUrlDecoder().decode(privateKey.strip()));
		this.subject = subject;
	}

	public String publicKey() {
		return Base64.getUrlEncoder().withoutPadding().encodeToString(publicKey);
	}

	public String authorization(URI endpoint, Instant now) {
		String token = Jwts.builder()
			.setHeaderParam("typ", "JWT")
			.setAudience(audienceOf(endpoint))
			.setExpiration(Date.from(now.plus(TOKEN_LIFETIME)))
			.setSubject(subject)
			.signWith(privateKey, SignatureAlgorithm.ES256)
			.compact();
		return "vapid t=" + token + ", k=" + publicKey();
	}

	/** RFC 8292 2절: aud는 푸시 구독 주소의 origin(스킴, 호스트, 기본이 아닌 포트)이다 */
	static String audienceOf(URI endpoint) {
		String origin = endpoint.getScheme() + "://" + endpoint.getHost();
		return endpoint.getPort() == -1 ? origin : origin + ":" + endpoint.getPort();
	}
}
