package xyz.ncookie.stargazer.domain.alert.application.dto;

import java.time.LocalTime;

import xyz.ncookie.stargazer.domain.alert.dto.request.UpdateAlertSettingRequest;
import xyz.ncookie.stargazer.domain.recommend.model.RecommendationLevel;
import xyz.ncookie.stargazer.domain.recommend.model.RecommendationPolicy;

public record UpdateAlertSettingCommand(
	Long memberId,
	boolean enabled,
	RecommendationLevel minLevel,
	RecommendationPolicy policy
) {

	/** 빠진 값은 화면 설정의 기본값과 같은 RecommendationPolicy.DEFAULT와 GOOD으로 채운다 */
	public static UpdateAlertSettingCommand from(Long memberId, UpdateAlertSettingRequest request) {
		RecommendationPolicy defaults = RecommendationPolicy.DEFAULT;
		RecommendationPolicy policy = new RecommendationPolicy(
			request.minClearHours() != null ? request.minClearHours() : defaults.minClearHours(),
			request.preferBefore() != null ? LocalTime.parse(request.preferBefore()) : defaults.preferBefore());
		return new UpdateAlertSettingCommand(
			memberId,
			request.enabled(),
			request.minLevel() != null ? request.minLevel() : RecommendationLevel.GOOD,
			policy);
	}
}
