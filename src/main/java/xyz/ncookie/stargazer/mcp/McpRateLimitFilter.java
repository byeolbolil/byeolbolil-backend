package xyz.ncookie.stargazer.mcp;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.OptionalLong;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.filter.OncePerRequestFilter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * /mcp에만 거는 호출 상한. 넘치면 도구를 부르기 전에 429와 Retry-After로 답한다. 인증보다 앞에 둬서 넘친 호출은 가볍게 끝낸다.
 */
@Slf4j
@RequiredArgsConstructor
public class McpRateLimitFilter extends OncePerRequestFilter {

	static final String MESSAGE = "요청이 너무 많아요. 잠시 뒤에 다시 시도해 주세요.";

	// JSON-RPC의 서버 오류 범위(-32000~-32099)에서 고른 값. 몸통은 사람이 읽으라고 두고, 클라이언트는 상태 코드로 판단한다
	private static final String BODY = "{\"jsonrpc\":\"2.0\",\"id\":null,\"error\":{\"code\":-32000,\"message\":\""
		+ MESSAGE + "\"}}";

	private final McpRateLimiter limiter;

	@Override
	protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
		throws ServletException, IOException {
		String client = ClientAddress.of(request);
		OptionalLong retryAfter = limiter.tryAcquire(client);
		if (retryAfter.isEmpty()) {
			chain.doFilter(request, response);
			return;
		}
		log.info("MCP 호출 상한을 넘었습니다. client={}", client);
		response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
		response.setHeader("Retry-After", String.valueOf(retryAfter.getAsLong()));
		response.setContentType(MediaType.APPLICATION_JSON_VALUE);
		response.setCharacterEncoding(StandardCharsets.UTF_8.name());
		response.getWriter().write(BODY);
	}

	@Configuration(proxyBeanMethods = false)
	@EnableConfigurationProperties(McpRateLimitProperties.class)
	static class Registration {

		@Bean
		FilterRegistrationBean<McpRateLimitFilter> mcpRateLimitFilter(McpRateLimiter limiter) {
			FilterRegistrationBean<McpRateLimitFilter> registration =
				new FilterRegistrationBean<>(new McpRateLimitFilter(limiter));
			registration.addUrlPatterns("/mcp");
			registration.setOrder(Ordered.HIGHEST_PRECEDENCE + 10);
			return registration;
		}
	}
}
