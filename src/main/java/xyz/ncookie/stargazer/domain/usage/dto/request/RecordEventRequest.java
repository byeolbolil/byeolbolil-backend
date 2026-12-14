package xyz.ncookie.stargazer.domain.usage.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import xyz.ncookie.stargazer.domain.usage.entity.UsageEvent;

@Schema(description = "화면 안에서 일어난 일 하나")
public record RecordEventRequest(

	@Schema(description = "일의 이름. 서버가 아는 목록에 있어야 하고 대소문자를 가리지 않는다", example = "PLACE_OPEN")
	@NotNull(message = "이름을 보내야 합니다.")
	UsageEvent name
) {
}
