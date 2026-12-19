package xyz.ncookie.stargazer.domain.feedback.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

public record GetFeedbackRequest(

	@Schema(description = "0부터 세는 쪽 번호", example = "0")
	@Min(value = 0, message = "page는 0 이상이어야 합니다.")
	Integer page,

	@Schema(description = "한 쪽의 수. 1~100, 기본 20", example = "20")
	@Min(value = 1, message = "size는 1 이상이어야 합니다.")
	@Max(value = 100, message = "size는 100 이하여야 합니다.")
	Integer size
) {
}
