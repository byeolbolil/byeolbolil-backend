package xyz.ncookie.stargazer.domain.alert.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import xyz.ncookie.stargazer.domain.recommend.model.RecommendationLevel;

@Schema(description = "좋은 밤 알림 설정. 맑은 시간 기준과 선호 시각은 화면 설정의 값을 그대로 보낸다")
public record UpdateAlertSettingRequest(

	@Schema(description = "알림을 받을지", example = "true", requiredMode = Schema.RequiredMode.REQUIRED)
	@NotNull(message = "enabled가 필요합니다.")
	Boolean enabled,

	@Schema(description = "이 등급 이상인 밤만 알린다. GOOD이나 STRONG. 기본 GOOD", example = "GOOD")
	RecommendationLevel minLevel,

	@Schema(description = "맑은 시간이 이만큼 이어지면 '별 보기 아주 좋아요'로 본다. 기본 3", example = "3")
	@Min(value = 1, message = "맑은 시간 기준은 1시간 이상이어야 합니다.")
	@Max(value = 8, message = "맑은 시간 기준은 8시간 이하이어야 합니다.")
	Integer minClearHours,

	@Schema(description = "이 시각 전에 맑은 시간을 우선한다(HH:mm). 기본 02:00", example = "02:00")
	@Pattern(regexp = "([01]\\d|2[0-3]):[0-5]\\d", message = "선호 시각은 HH:mm이어야 합니다.")
	String preferBefore
) {
}
