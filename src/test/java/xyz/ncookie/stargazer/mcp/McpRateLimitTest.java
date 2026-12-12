package xyz.ncookie.stargazer.mcp;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

import xyz.ncookie.stargazer.support.IntegrationTestSupport;

/**
 * /mcp의 호출 상한. MockMvc의 연결 주소는 127.0.0.1이라 Caddy를 거친 것처럼 X-Forwarded-For로 주소를 정한다.
 */
class McpRateLimitTest extends IntegrationTestSupport {

	@Value("${mcp.rate-limit.per-client-per-minute}")
	private int perClientPerMinute;

	@Test
	@DisplayName("한 주소가 상한을 넘으면 429와 Retry-After로 답하고, 다른 주소는 그대로 부른다")
	void tooManyRequests() {
		for (int i = 0; i < perClientPerMinute; i++) {
			assertThat(listTools("203.0.113.7")).hasStatusOk();
		}

		MvcTestResult limited = listTools("203.0.113.7");
		assertThat(limited).hasStatus(429);
		assertThat(limited.getResponse().getHeader("Retry-After")).isNotBlank();
		assertThat(limited).bodyJson().extractingPath("$.error.message").isEqualTo(McpRateLimitFilter.MESSAGE);

		assertThat(listTools("198.51.100.20")).hasStatusOk();
	}

	@Test
	@DisplayName("상한은 /mcp에만 건다")
	void onlyMcp() {
		for (int i = 0; i <= perClientPerMinute; i++) {
			listTools("203.0.113.8");
		}

		assertThat(mvc.get().uri("/api/v1/recommendations/sky").param("lat", "37.62633").param("lon", "128.73942")
			.header("X-Forwarded-For", "203.0.113.8").exchange()).hasStatusOk();
	}

	private MvcTestResult listTools(String client) {
		return mvc.post().uri("/mcp")
			.contentType(MediaType.APPLICATION_JSON)
			.header("Accept", "application/json, text/event-stream")
			.header("X-Forwarded-For", client)
			.content("{\"jsonrpc\":\"2.0\",\"id\":1,\"method\":\"tools/list\",\"params\":{}}")
			.exchange();
	}
}
