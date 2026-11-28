package xyz.ncookie.stargazer.domain.alert.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;
import xyz.ncookie.stargazer.domain.alert.entity.AlertSetting;
import xyz.ncookie.stargazer.domain.recommend.model.RecommendationLevel;
import xyz.ncookie.stargazer.domain.recommend.model.RecommendationPolicy;

@Schema(description = "좋은 밤 알림 설정")
public record AlertSettingResponse(

	@Schema(description = "알림을 받는지", example = "true")
	boolean enabled,

	@Schema(description = "이 등급 이상인 밤만 알린다", example = "GOOD")
	RecommendationLevel minLevel,

	@Schema(description = "서버가 등급을 매길 때 쓰는 맑은 시간 기준", example = "3")
	int minClearHours,

	@Schema(description = "서버가 등급을 매길 때 쓰는 선호 시각(HH:mm)", example = "02:00")
	String preferBefore,

	@Schema(description = "이 계정에 등록된 기기의 수. 0이면 켜 두어도 받을 곳이 없다", example = "1")
	int devices
) {

	/** 한 번도 설정하지 않은 사람 */
	public static AlertSettingResponse defaults(int devices) {
		RecommendationPolicy policy = RecommendationPolicy.DEFAULT;
		return new AlertSettingResponse(false, RecommendationLevel.GOOD, policy.minClearHours(),
			policy.preferBefore().toString(), devices);
	}

	public static AlertSettingResponse of(AlertSetting setting, int devices) {
		return new AlertSettingResponse(setting.isEnabled(), setting.getMinLevel(), setting.getMinClearHours(),
			setting.getPreferBefore().toString(), devices);
	}
}
