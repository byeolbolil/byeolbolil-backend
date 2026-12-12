package xyz.ncookie.stargazer.domain.usage.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;
import xyz.ncookie.stargazer.domain.usage.entity.UsageDaily;

@Schema(description = "하루 동안 센 수 하나")
public record UsageDailyResponse(
	@Schema(description = "한국 시간의 날짜", example = "2026-12-13")
	String date,
	@Schema(description = "VISIT 또는 MCP_TOOL")
	String kind,
	@Schema(description = "VISIT는 출처:화면(MCP:SPOT), MCP_TOOL은 도구 이름", example = "MCP:SPOT")
	String name,
	long count
) {
	public static UsageDailyResponse from(UsageDaily usage) {
		return new UsageDailyResponse(usage.getUsageDate().toString(), usage.getKind(), usage.getName(),
			usage.getCount());
	}
}
