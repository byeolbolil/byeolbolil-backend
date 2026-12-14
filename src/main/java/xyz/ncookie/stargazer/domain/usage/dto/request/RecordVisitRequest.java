package xyz.ncookie.stargazer.domain.usage.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import xyz.ncookie.stargazer.domain.usage.entity.VisitLanding;
import xyz.ncookie.stargazer.domain.usage.entity.VisitSource;

@Schema(description = "바깥 링크로 들어온 방문 하나")
public record RecordVisitRequest(

	@Schema(description = "링크의 출처. mcp, share, kakao, insta, threads, naver, cafe 중 하나이고 대소문자를 가리지 않는다", example = "mcp")
	@NotNull(message = "출처를 보내야 합니다.")
	VisitSource source,

	@Schema(description = "처음 연 화면. SPOT은 /s/..., PLACE는 /at/..., HOME은 첫 화면", example = "SPOT")
	@NotNull(message = "처음 연 화면을 보내야 합니다.")
	VisitLanding landing
) {
}
