package xyz.ncookie.stargazer.domain.alert.application.dto;

import xyz.ncookie.stargazer.domain.alert.dto.request.RegisterPushSubscriptionRequest;

public record RegisterPushSubscriptionCommand(Long memberId, String endpoint, String p256dh, String auth) {

	public static RegisterPushSubscriptionCommand from(Long memberId, RegisterPushSubscriptionRequest request) {
		return new RegisterPushSubscriptionCommand(
			memberId, request.endpoint().strip(), request.keys().p256dh().strip(), request.keys().auth().strip());
	}
}
