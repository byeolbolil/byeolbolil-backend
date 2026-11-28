package xyz.ncookie.stargazer.domain.alert.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import xyz.ncookie.stargazer.domain.alert.entity.PushSubscription;

@Schema(description = "이 기기의 푸시 구독. 브라우저의 PushSubscription.toJSON()과 같은 모양이다")
public record RegisterPushSubscriptionRequest(

	@Schema(description = "푸시 서비스의 구독 주소", example = "https://fcm.googleapis.com/fcm/send/dQw4w9WgXcQ:APA91b",
		requiredMode = Schema.RequiredMode.REQUIRED)
	@NotBlank(message = "구독 주소가 필요합니다.")
	@Size(max = PushSubscription.ENDPOINT_MAX_LENGTH, message = "구독 주소가 너무 깁니다.")
	String endpoint,

	@Schema(requiredMode = Schema.RequiredMode.REQUIRED)
	@NotNull(message = "구독 키가 필요합니다.")
	@Valid
	Keys keys
) {

	@Schema(description = "본문을 암호화할 브라우저의 키. 둘 다 base64url이다")
	public record Keys(

		@Schema(description = "P-256 공개키(65바이트)", requiredMode = Schema.RequiredMode.REQUIRED)
		@NotBlank(message = "p256dh가 필요합니다.")
		@Size(max = 120)
		String p256dh,

		@Schema(description = "auth 비밀(16바이트)", requiredMode = Schema.RequiredMode.REQUIRED)
		@NotBlank(message = "auth가 필요합니다.")
		@Size(max = 40)
		String auth
	) {
	}
}
