package xyz.ncookie.stargazer.domain.alert.application;

import java.time.Clock;
import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import lombok.extern.slf4j.Slf4j;
import xyz.ncookie.stargazer.domain.alert.application.dto.RegisterPushSubscriptionCommand;
import xyz.ncookie.stargazer.domain.alert.application.dto.UpdateAlertSettingCommand;
import xyz.ncookie.stargazer.domain.alert.domain.AlertDomainService;
import xyz.ncookie.stargazer.domain.alert.dto.response.AlertSettingResponse;
import xyz.ncookie.stargazer.domain.alert.dto.response.PushKeyResponse;
import xyz.ncookie.stargazer.domain.alert.entity.AlertSetting;
import xyz.ncookie.stargazer.domain.alert.exception.AlertErrorCode;
import xyz.ncookie.stargazer.domain.alert.exception.AlertException;
import xyz.ncookie.stargazer.domain.alert.model.AlertMessage;
import xyz.ncookie.stargazer.domain.alert.webpush.WebPushClient;
import xyz.ncookie.stargazer.domain.member.domain.MemberDomainService;
import xyz.ncookie.stargazer.domain.member.entity.Member;

/**
 * 이 기기의 푸시 구독과 사람마다의 알림 설정(docs/decisions.md 2026-11-27 "좋은 밤 알림").
 * VAPID 키가 없는 서버에서는 구독 API가 503으로 답한다. 설정은 그래도 저장한다.
 */
@Slf4j
@Service
public class AlertApplicationService {

	/** 처음 켰을 때 보내는 확인 알림. 이 기기로 알림이 오는지 바로 알 수 있게 한다 */
	static final AlertMessage ENABLED_CONFIRMATION = new AlertMessage(
		null, null, "별볼일 알림을 켰어요", "저장한 장소에 별 보기 좋은 밤이 오면 알려 드릴게요.", "/", "", 0);

	private final AlertDomainService alertDomainService;
	private final MemberDomainService memberDomainService;
	private final AlertDelivery alertDelivery;
	private final TransactionTemplate transactionTemplate;
	private final WebPushClient webPushClient;
	private final Clock clock;

	public AlertApplicationService(
		AlertDomainService alertDomainService,
		MemberDomainService memberDomainService,
		AlertDelivery alertDelivery,
		WebPushClient webPushClient,
		PlatformTransactionManager transactionManager,
		Clock clock
	) {
		this.alertDomainService = alertDomainService;
		this.memberDomainService = memberDomainService;
		this.alertDelivery = alertDelivery;
		this.webPushClient = webPushClient;
		this.transactionTemplate = new TransactionTemplate(transactionManager);
		this.clock = clock;
	}

	public PushKeyResponse publicKey() {
		requireEnabled();
		return new PushKeyResponse(webPushClient.publicKey());
	}

	/**
	 * 이 기기를 등록한다. 알림이 이미 켜져 있는데 이 사람에게 처음 생긴 기기라면 그 기기에만 확인 알림을 보낸다.
	 * 다른 기기로 먼저 켜 둔 사람이 새 기기에서 켜면 설정은 꺼짐에서 켜짐으로 바뀌지 않기 때문이다.
	 */
	public void register(RegisterPushSubscriptionCommand command) {
		requireEnabled();
		Optional<AlertDelivery.Target> confirm = transactionTemplate.execute(status -> {
			Member member = memberDomainService.findById(command.memberId());
			AlertDomainService.Registration registration = alertDomainService.register(
				member, command.endpoint(), command.p256dh(), command.auth(), clock.instant());
			boolean on = alertDomainService.findSetting(member.getId()).map(AlertSetting::isEnabled).orElse(false);
			return on && registration.newForMember()
				? Optional.of(AlertDelivery.Target.of(registration.subscription()))
				: Optional.<AlertDelivery.Target>empty();
		});

		confirm.ifPresent(target -> {
			int accepted = alertDelivery.send(List.of(target), ENABLED_CONFIRMATION);
			log.info("회원 {}의 새 기기에 확인 알림을 보냈다. 받음={}", command.memberId(), accepted == 1);
		});
	}

	public void unregister(Long memberId, String endpoint) {
		requireEnabled();
		transactionTemplate.executeWithoutResult(status -> alertDomainService.unregister(memberId, endpoint.strip()));
	}

	public AlertSettingResponse getSetting(Long memberId) {
		return transactionTemplate.execute(status -> {
			int devices = alertDomainService.findSubscriptions(memberId).size();
			return alertDomainService.findSetting(memberId)
				.map(setting -> AlertSettingResponse.of(setting, devices))
				.orElseGet(() -> AlertSettingResponse.defaults(devices));
		});
	}

	/**
	 * 설정을 바꾼다. 꺼져 있다가 켜지면 그 사람의 모든 기기(많아야 10대)에 확인 알림을 한 건 보낸다.
	 * 확인 알림은 저장한 뒤 트랜잭션 밖에서 보내고, 보내지 못해도 설정은 그대로 둔다.
	 */
	public AlertSettingResponse updateSetting(UpdateAlertSettingCommand command) {
		Changed changed = transactionTemplate.execute(status -> {
			Member member = memberDomainService.findById(command.memberId());
			boolean wasOff = alertDomainService.changeSetting(
				member, command.enabled(), command.minLevel(), command.policy(), clock.instant());
			List<AlertDelivery.Target> targets = alertDomainService.findSubscriptions(member.getId()).stream()
				.map(AlertDelivery.Target::of)
				.toList();
			return new Changed(wasOff && command.enabled(), targets);
		});

		if (changed.turnedOn() && alertDelivery.isEnabled() && !changed.targets().isEmpty()) {
			int accepted = alertDelivery.send(changed.targets(), ENABLED_CONFIRMATION);
			log.info("회원 {}의 알림을 켜고 확인 알림을 {}대 중 {}대에 보냈다", command.memberId(), changed.targets().size(), accepted);
		}
		return getSetting(command.memberId());
	}

	private void requireEnabled() {
		if (!webPushClient.isEnabled()) {
			throw new AlertException(AlertErrorCode.PUSH_UNAVAILABLE);
		}
	}

	private record Changed(boolean turnedOn, List<AlertDelivery.Target> targets) {
	}
}
