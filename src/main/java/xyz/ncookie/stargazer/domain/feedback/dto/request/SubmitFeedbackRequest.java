package xyz.ncookie.stargazer.domain.feedback.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import xyz.ncookie.stargazer.domain.feedback.entity.FeedbackCategory;

@Schema(description = "일반 피드백. 로그인하지 않아도 보낼 수 있다")
public record SubmitFeedbackRequest(

	@Schema(description = "갈래. FORECAST, SPOT, APP, IDEA, OTHER", example = "FORECAST")
	@NotNull(message = "갈래를 골라 주세요.")
	FeedbackCategory category,

	@Schema(description = "의견. 1~1000자", example = "구름 지도가 실제보다 맑게 보였어요.")
	@NotBlank(message = "의견을 적어 주세요.")
	@Size(max = 1000, message = "의견은 1000자까지 적을 수 있어요.")
	String comment,

	@Schema(description = "의견을 남긴 화면의 경로. 200자까지", example = "/s/1/2026-12-20")
	@Size(max = 200, message = "경로는 200자까지예요.")
	String path
) {
}
