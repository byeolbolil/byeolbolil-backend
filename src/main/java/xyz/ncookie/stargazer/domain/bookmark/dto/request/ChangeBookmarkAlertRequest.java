package xyz.ncookie.stargazer.domain.bookmark.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

@Schema(description = "저장한 장소의 알림 켜고 끄기 요청")
public record ChangeBookmarkAlertRequest(
	@Schema(description = "이 장소에 좋은 밤 알림을 보낼지", example = "false", requiredMode = Schema.RequiredMode.REQUIRED)
	@NotNull(message = "enabled는 필수입니다.")
	Boolean enabled
) {
}
