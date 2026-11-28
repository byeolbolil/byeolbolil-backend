package xyz.ncookie.stargazer.domain.alert.domain;

import java.net.URI;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Base64;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

import org.springframework.stereotype.Service;

import lombok.RequiredArgsConstructor;
import xyz.ncookie.stargazer.domain.alert.entity.AlertSetting;
import xyz.ncookie.stargazer.domain.alert.entity.NightAlert;
import xyz.ncookie.stargazer.domain.alert.entity.PushSubscription;
import xyz.ncookie.stargazer.domain.alert.exception.AlertErrorCode;
import xyz.ncookie.stargazer.domain.alert.exception.AlertException;
import xyz.ncookie.stargazer.domain.alert.model.AlertMessage;
import xyz.ncookie.stargazer.domain.alert.model.SentAlert;
import xyz.ncookie.stargazer.domain.alert.repository.AlertSettingRepository;
import xyz.ncookie.stargazer.domain.alert.repository.NightAlertRepository;
import xyz.ncookie.stargazer.domain.alert.repository.PushSubscriptionRepository;
import xyz.ncookie.stargazer.domain.alert.webpush.P256;
import xyz.ncookie.stargazer.domain.member.entity.Member;
import xyz.ncookie.stargazer.domain.recommend.model.RecommendationLevel;
import xyz.ncookie.stargazer.domain.recommend.model.RecommendationPolicy;

/**
 * 푸시 구독, 알림 설정, 보낸 알림의 규칙.
 */
@Service
@RequiredArgsConstructor
public class AlertDomainService {

	/**
	 * 구독 주소로 받는 푸시 서비스. 서버가 이 주소로 요청을 보내므로 아무 주소나 받으면 서버를 다른 곳에 요청을 보내는
	 * 도구로 쓸 수 있다. 크롬(FCM), 파이어폭스(Mozilla autopush), 사파리(Apple), 엣지(WNS)의 호스트다.
	 */
	private static final List<String> PUSH_SERVICE_HOSTS = List.of(
		"fcm.googleapis.com", ".push.services.mozilla.com", ".push.apple.com", ".notify.windows.com");
	private static final int AUTH_SECRET_LENGTH = 16;

	private final PushSubscriptionRepository pushSubscriptionRepository;
	private final AlertSettingRepository alertSettingRepository;
	private final NightAlertRepository nightAlertRepository;

	public Optional<AlertSetting> findSetting(Long memberId) {
		return alertSettingRepository.findByMember_Id(memberId);
	}

	public List<AlertSetting> findEnabledSettings() {
		return alertSettingRepository.findAllByEnabledTrue();
	}

	/**
	 * @return 바꾸기 전에 꺼져 있었는지(처음 만드는 설정은 꺼져 있던 것으로 본다)
	 */
	public boolean changeSetting(Member member, boolean enabled, RecommendationLevel minLevel,
		RecommendationPolicy policy, Instant now) {
		if (minLevel != RecommendationLevel.GOOD && minLevel != RecommendationLevel.STRONG) {
			throw new AlertException(AlertErrorCode.INVALID_MIN_LEVEL);
		}
		AlertSetting setting = alertSettingRepository.findByMember_Id(member.getId())
			.orElseGet(() -> alertSettingRepository.save(new AlertSetting(member, now)));
		boolean wasOff = !setting.isEnabled();
		setting.change(enabled, minLevel, policy, now);
		return wasOff;
	}

	public List<PushSubscription> findSubscriptions(Long memberId) {
		return pushSubscriptionRepository.findAllByMember_Id(memberId);
	}

	/** 같은 주소가 이미 있으면 그 줄을 고쳐 쓴다. 다른 사람이 그 기기에서 등록하면 그 사람의 구독이 된다 */
	public PushSubscription register(Member member, String endpoint, String p256dh, String auth, Instant now) {
		validateEndpoint(endpoint);
		validateKeys(p256dh, auth);
		return pushSubscriptionRepository.findByEndpoint(endpoint)
			.map(existing -> {
				existing.renew(member, p256dh, auth, now);
				return existing;
			})
			.orElseGet(() -> pushSubscriptionRepository.save(new PushSubscription(member, endpoint, p256dh, auth, now)));
	}

	/** 없는 구독이면 지운 것으로 본다. 로그아웃할 때 여러 번 불러도 되게 하려는 것이다 */
	public void unregister(Long memberId, String endpoint) {
		pushSubscriptionRepository.findByEndpoint(endpoint).ifPresent(subscription -> {
			if (!subscription.isOwnedBy(memberId)) {
				throw new AlertException(AlertErrorCode.SUBSCRIPTION_FORBIDDEN);
			}
			pushSubscriptionRepository.delete(subscription);
		});
	}

	/** 푸시 서비스가 없어졌다고 답한 구독 */
	public void deleteSubscription(Long subscriptionId) {
		pushSubscriptionRepository.deleteById(subscriptionId);
	}

	public List<SentAlert> findSent(Long memberId, LocalDate from, LocalDate to) {
		return nightAlertRepository.findAllByMember_IdAndNightDateBetween(memberId, from, to).stream()
			.map(alert -> new SentAlert(alert.getNightDate(), alert.getKind(), alert.getPlaceName(), alert.getUrl()))
			.toList();
	}

	public void recordSent(Member member, AlertMessage message, Instant now) {
		nightAlertRepository.save(new NightAlert(member, message.date(), message.kind(), message.placeName(),
			message.placeCount(), message.url(), now));
	}

	/** 탈퇴하는 회원의 구독, 설정, 보낸 알림. 모두 회원을 가리키므로 회원보다 먼저 지운다 */
	public void deleteAllByMemberId(Long memberId) {
		nightAlertRepository.deleteAllByMemberId(memberId);
		pushSubscriptionRepository.deleteAllByMemberId(memberId);
		alertSettingRepository.deleteAllByMemberId(memberId);
	}

	static void validateEndpoint(String endpoint) {
		URI uri;
		try {
			uri = URI.create(endpoint);
		} catch (IllegalArgumentException e) {
			throw new AlertException(AlertErrorCode.UNSUPPORTED_PUSH_SERVICE);
		}
		String host = uri.getHost() == null ? "" : uri.getHost().toLowerCase(Locale.ROOT);
		boolean known = PUSH_SERVICE_HOSTS.stream()
			.anyMatch(allowed -> allowed.startsWith(".") ? host.endsWith(allowed) : host.equals(allowed));
		if (!"https".equals(uri.getScheme()) || uri.getUserInfo() != null || !known) {
			throw new AlertException(AlertErrorCode.UNSUPPORTED_PUSH_SERVICE);
		}
	}

	static void validateKeys(String p256dh, String auth) {
		try {
			P256.publicKey(Base64.getUrlDecoder().decode(p256dh));
			if (Base64.getUrlDecoder().decode(auth).length != AUTH_SECRET_LENGTH) {
				throw new AlertException(AlertErrorCode.INVALID_SUBSCRIPTION_KEY);
			}
		} catch (IllegalArgumentException e) {
			throw new AlertException(AlertErrorCode.INVALID_SUBSCRIPTION_KEY);
		}
	}
}
