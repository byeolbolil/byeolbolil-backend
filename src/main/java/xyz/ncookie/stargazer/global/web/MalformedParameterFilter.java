package xyz.ncookie.stargazer.global.web;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

import org.apache.tomcat.util.http.InvalidParameterException;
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
import tools.jackson.databind.ObjectMapper;
import xyz.ncookie.stargazer.global.dto.CommonResponse;

/**
 * 파라미터를 읽지 못하는 요청(예: UTF-8이 아닌 {@code %BF%C0})을 다른 필터보다 먼저 400으로 끝낸다.
 *
 * Tomcat 11은 이런 요청에서 {@code getParameter}를 부르는 곳마다 {@link InvalidParameterException}을 던진다.
 * 처음 부르는 곳이 Spring Security의 소셜 로그인 필터라서 500으로 바뀌어 /error로 넘어갔고, 공개 API에서도 401이 나갔다.
 * 여기서 한 번 먼저 읽어 보고, 실패하면 공통 응답 형식의 400으로 답한다.
 */
@Slf4j
@RequiredArgsConstructor
public class MalformedParameterFilter extends OncePerRequestFilter {

	static final String MESSAGE = "요청 파라미터를 읽을 수 없습니다. 값은 UTF-8로 퍼센트 인코딩해야 합니다.";

	private final ObjectMapper objectMapper;

	@Override
	protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
		throws ServletException, IOException {

		try {
			request.getParameterMap();
		} catch (InvalidParameterException e) {
			log.debug("파라미터를 읽지 못한 요청: {}", request.getRequestURI(), e);
			int status = e.getErrorCode() >= 400 && e.getErrorCode() < 500
				? e.getErrorCode()
				: HttpStatus.BAD_REQUEST.value();
			response.setStatus(status);
			response.setContentType(MediaType.APPLICATION_JSON_VALUE);
			response.setCharacterEncoding(StandardCharsets.UTF_8.name());
			objectMapper.writeValue(response.getWriter(), CommonResponse.error(status, MESSAGE, null));
			return;
		}
		chain.doFilter(request, response);
	}

	@Configuration(proxyBeanMethods = false)
	static class Registration {

		/**
		 * 본문의 문자 인코딩을 정하는 CharacterEncodingFilter(HIGHEST_PRECEDENCE) 바로 뒤, 보안 필터보다 앞에 둔다.
		 */
		@Bean
		FilterRegistrationBean<MalformedParameterFilter> malformedParameterFilter(ObjectMapper objectMapper) {
			FilterRegistrationBean<MalformedParameterFilter> registration =
				new FilterRegistrationBean<>(new MalformedParameterFilter(objectMapper));
			registration.setOrder(Ordered.HIGHEST_PRECEDENCE + 1);
			return registration;
		}
	}
}
