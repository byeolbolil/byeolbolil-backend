package xyz.ncookie.stargazer.domain.alert.application;

import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import lombok.extern.slf4j.Slf4j;
import tools.jackson.databind.ObjectMapper;
import xyz.ncookie.stargazer.domain.alert.domain.AlertDomainService;
import xyz.ncookie.stargazer.domain.alert.entity.NightAlertKind;
import xyz.ncookie.stargazer.domain.alert.entity.PushSubscription;
import xyz.ncookie.stargazer.domain.alert.model.AlertMessage;
import xyz.ncookie.stargazer.domain.alert.webpush.WebPushClient;
import xyz.ncookie.stargazer.domain.alert.webpush.WebPushClient.Delivery;
import xyz.ncookie.stargazer.domain.alert.webpush.WebPushClient.Urgency;

/**
 * 알림 한 건을 한 사람의 모든 기기에 보낸다. 푸시 서비스가 없어졌다고 답한 구독은 지운다.
 * 외부 호출이라 트랜잭션 밖에서 부른다.
 */
@Slf4j
@Component
class AlertDelivery {

	/** 예고는 다음 날 아침까지 기기를 기다려도 쓸모가 있다. 정책값 */
	private static final Duration PREVIEW_TTL = Duration.ofHours(12);
	/** 확정과 취소는 그날 저녁 안에 닿아야 쓸모가 있다. 15:00에 보내 21:00까지 기다린다. 정책값 */
	private static final Duration TONIGHT_TTL = Duration.ofHours(6);
	private static final Duration CONFIRMATION_TTL = Duration.ofHours(1);

	private final WebPushClient webPushClient;
	private final AlertDomainService alertDomainService;
	private final ObjectMapper objectMapper;
	private final TransactionTemplate transactionTemplate;

	AlertDelivery(WebPushClient webPushClient, AlertDomainService alertDomainService, ObjectMapper objectMapper,
		PlatformTransactionManager transactionManager) {
		this.webPushClient = webPushClient;
		this.alertDomainService = alertDomainService;
		this.objectMapper = objectMapper;
		this.transactionTemplate = new TransactionTemplate(transactionManager);
	}

	boolean isEnabled() {
		return webPushClient.isEnabled();
	}

	/** @return 받은 기기의 수 */
	int send(List<Target> targets, AlertMessage message) {
		String payload = payloadOf(message);
		Duration ttl = message.kind() == null ? CONFIRMATION_TTL
			: message.kind() == NightAlertKind.PREVIEW ? PREVIEW_TTL : TONIGHT_TTL;
		Urgency urgency = message.kind() == NightAlertKind.PREVIEW || message.kind() == null ? Urgency.NORMAL : Urgency.HIGH;

		int accepted = 0;
		for (Target target : targets) {
			Delivery delivery = webPushClient.send(target.endpoint(), target.p256dh(), target.auth(), payload, ttl, urgency);
			if (delivery == Delivery.ACCEPTED) {
				accepted++;
			} else if (delivery == Delivery.GONE) {
				log.info("없어진 구독을 지운다. subscription={}", target.subscriptionId());
				transactionTemplate.executeWithoutResult(status -> alertDomainService.deleteSubscription(target.subscriptionId()));
			}
		}
		return accepted;
	}

	/** 서비스 워커(프론트의 public/sw.js)가 읽는 본문 */
	String payloadOf(AlertMessage message) {
		Map<String, Object> payload = new LinkedHashMap<>();
		payload.put("title", message.title());
		payload.put("body", message.body());
		payload.put("url", message.url());
		payload.put("tag", message.tag());
		payload.put("kind", message.kind() != null ? message.kind().name() : "ENABLED");
		payload.put("date", message.date() != null ? message.date().toString() : null);
		return objectMapper.writeValueAsString(payload);
	}

	/** 트랜잭션 밖에서 쓰려고 엔티티에서 옮겨 둔 구독 */
	record Target(Long subscriptionId, String endpoint, String p256dh, String auth) {

		static Target of(PushSubscription subscription) {
			return new Target(subscription.getId(), subscription.getEndpoint(), subscription.getP256dh(),
				subscription.getAuth());
		}
	}
}
