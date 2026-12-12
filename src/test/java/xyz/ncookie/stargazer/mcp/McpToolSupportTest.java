package xyz.ncookie.stargazer.mcp;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;

import java.util.Map;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import io.modelcontextprotocol.spec.McpSchema.CallToolResult;
import io.modelcontextprotocol.spec.McpSchema.TextContent;
import jakarta.validation.Validation;
import tools.jackson.databind.json.JsonMapper;
import xyz.ncookie.stargazer.domain.usage.application.UsageApplicationService;

class McpToolSupportTest {

	@Test
	@DisplayName("호출을 세다가 실패해도 도구의 결과는 그대로다")
	void countingFailureDoesNotBreakTheTool() {
		UsageApplicationService usage = mock(UsageApplicationService.class);
		doThrow(new IllegalStateException("세지 못함")).when(usage).recordMcpToolCall("search_spots");
		McpToolSupport support = new McpToolSupport(
			Validation.buildDefaultValidatorFactory().getValidator(), JsonMapper.builder().build(), usage);

		CallToolResult result = support.run("search_spots", () -> Map.of("ok", true));

		assertThat(result.isError()).isNotEqualTo(true);
		assertThat(((TextContent) result.content().get(0)).text()).isEqualTo("{\"ok\":true}");
	}
}
