package xyz.ncookie.stargazer.domain.report.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Min;

@Schema(description = "전국 최근 후기 조회")
public record RecentReportsRequest(

	@Schema(description = "쪽 번호. 0부터, 빼면 0", example = "0")
	@Min(value = 0, message = "쪽 번호는 0 이상이어야 합니다.")
	Integer page
) {
}
