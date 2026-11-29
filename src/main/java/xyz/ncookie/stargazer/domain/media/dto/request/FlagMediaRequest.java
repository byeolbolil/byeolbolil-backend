package xyz.ncookie.stargazer.domain.media.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import xyz.ncookie.stargazer.domain.media.entity.FlagReason;

@Schema(description = "사진이나 영상 신고. 내용 자체가 부적절할 때만 받는다")
public record FlagMediaRequest(

	@Schema(description = "UNRELATED 관계없는 사진, AD 광고, ABUSE 욕설, OFFENSIVE 불쾌한 사진, PRIVATE_LOCATION 사유지나 개인 위치", example = "AD",
		requiredMode = Schema.RequiredMode.REQUIRED)
	@NotNull
	FlagReason reason
) {
}
