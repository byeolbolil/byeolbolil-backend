package xyz.ncookie.stargazer.domain.alert.webpush;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.util.Base64;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.RequestEntity;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;

import lombok.extern.slf4j.Slf4j;

/**
 * 구독 하나에 Web Push 메시지 하나를 보낸다. RFC 8030 5절의 요청에 RFC 8291 본문과 RFC 8292 머리를 싣는다.
 *
 * 앱의 RestTemplate으로 보내므로 테스트에서는 ExternalApiStubs가 가로챈다.
 * VAPID 키가 비어 있으면 꺼져 있고, 꺼져 있으면 알림 스케줄과 구독 API가 돌지 않는다.
 */
@Slf4j
@Component
public class WebPushClient {

	public enum Delivery {
		/** 푸시 서비스가 받았다 */
		ACCEPTED,
		/** 구독이 없어졌다(404, 410). 지워야 한다 */
		GONE,
		/** 그 밖의 실패. 구독은 그대로 둔다 */
		FAILED
	}

	public enum Urgency {
		NORMAL("normal"), HIGH("high");

		private final String header;

		Urgency(String header) {
			this.header = header;
		}
	}

	private final RestTemplate restTemplate;
	private final Clock clock;
	private final Vapid vapid;

	public WebPushClient(
		RestTemplate restTemplate,
		Clock clock,
		@Value("${push.vapid.public-key:}") String publicKey,
		@Value("${push.vapid.private-key:}") String privateKey,
		@Value("${push.vapid.subject:}") String subject
	) {
		this.restTemplate = restTemplate;
		this.clock = clock;
		boolean configured = publicKey != null && !publicKey.isBlank() && privateKey != null && !privateKey.isBlank();
		this.vapid = configured ? new Vapid(publicKey, privateKey, subject) : null;
		if (!configured) {
			log.warn("VAPID 키가 없어 좋은 밤 알림을 끈다");
		}
	}

	public boolean isEnabled() {
		return vapid != null;
	}

	/** base64url로 적은 VAPID 공개키. 꺼져 있으면 null */
	public String publicKey() {
		return vapid != null ? vapid.publicKey() : null;
	}

	/**
	 * @param p256dh base64url로 적은 구독의 공개키
	 * @param auth   base64url로 적은 구독의 auth 비밀
	 * @param ttl    푸시 서비스가 기기를 기다려 주는 시간. 지나면 버린다
	 */
	public Delivery send(String endpoint, String p256dh, String auth, String payload, Duration ttl, Urgency urgency) {
		if (vapid == null) {
			return Delivery.FAILED;
		}
		URI uri = URI.create(endpoint);
		byte[] body = WebPushEncryption.encrypt(
			payload.getBytes(StandardCharsets.UTF_8),
			Base64.getUrlDecoder().decode(p256dh),
			Base64.getUrlDecoder().decode(auth));

		HttpHeaders headers = new HttpHeaders();
		headers.set(HttpHeaders.AUTHORIZATION, vapid.authorization(uri, clock.instant()));
		headers.set("TTL", String.valueOf(ttl.toSeconds()));
		headers.set("Urgency", urgency.header);
		headers.set(HttpHeaders.CONTENT_ENCODING, "aes128gcm");
		headers.setContentType(MediaType.APPLICATION_OCTET_STREAM);

		try {
			restTemplate.exchange(new RequestEntity<>(body, headers, org.springframework.http.HttpMethod.POST, uri), Void.class);
			return Delivery.ACCEPTED;
		} catch (HttpStatusCodeException e) {
			if (e.getStatusCode().value() == HttpStatus.NOT_FOUND.value()
				|| e.getStatusCode().value() == HttpStatus.GONE.value()) {
				return Delivery.GONE;
			}
			log.warn("푸시 서비스가 거절했다. host={}, status={}, body={}", uri.getHost(), e.getStatusCode(),
				e.getResponseBodyAsString());
			return Delivery.FAILED;
		} catch (RestClientException e) {
			log.warn("푸시 서비스에 닿지 못했다. host={}", uri.getHost(), e);
			return Delivery.FAILED;
		}
	}
}
