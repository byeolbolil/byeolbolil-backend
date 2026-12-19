package xyz.ncookie.stargazer.domain.plan.dto.request;

import java.util.List;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import xyz.ncookie.stargazer.domain.feedback.entity.MismatchReason;
import xyz.ncookie.stargazer.domain.feedback.entity.MissedReason;

@Schema(description = "계획한 밤을 두고 남기는 피드백. 다녀왔으면 matched를, 같지 않았으면 reasons를, 가지 않았으면 missedReason을 보낸다")
public record SubmitPlanFeedbackRequest(
	@Schema(description = "다녀왔는지")
	@NotNull(message = "다녀왔는지 골라 주세요.")
	Boolean went,

	@Schema(description = "다녀왔을 때만. 앱이 말한 것과 같았는지")
	Boolean matched,

	@Schema(description = "같지 않았을 때만. 하나 이상. CLOUD, SKY_BRIGHTNESS, NEARBY_LIGHT, ACCESS, OTHER")
	@Size(max = 5, message = "다른 점은 다섯 가지까지 고를 수 있어요.")
	List<MismatchReason> reasons,

	@Schema(description = "가지 않았을 때만. FORECAST, SCHEDULE, OTHER")
	MissedReason missedReason,

	@Schema(description = "글. 300자까지")
	@Size(max = 300, message = "글은 300자까지 적을 수 있어요.")
	String comment
) {
}
