package xyz.ncookie.stargazer.domain.alert.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

@Schema(description = "지울 구독")
public record DeletePushSubscriptionRequest(

	@Schema(description = "등록할 때 보낸 구독 주소", requiredMode = Schema.RequiredMode.REQUIRED)
	@NotBlank(message = "구독 주소가 필요합니다.")
	String endpoint
) {
}
