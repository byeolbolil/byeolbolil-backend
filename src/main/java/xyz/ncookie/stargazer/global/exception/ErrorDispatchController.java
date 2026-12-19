package xyz.ncookie.stargazer.global.exception;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

import org.springframework.boot.webmvc.error.ErrorController;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Hidden;
import jakarta.servlet.RequestDispatcher;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import tools.jackson.databind.ObjectMapper;
import xyz.ncookie.stargazer.global.dto.CommonResponse;

/**
 * 컨트롤러 밖(필터나 컨테이너)에서 난 오류가 넘어오는 /error를 공통 응답 형식으로 답한다.
 *
 * Spring Boot의 기본 오류 컨트롤러는 timestamp, path 같은 다른 모양의 본문을 쓴다. 예외 문구는 내부 사정이 드러나므로
 * 싣지 않고 상태별로 정해 둔 문구만 보낸다. 본문은 Accept와 상관없이 JSON으로 직접 쓴다. 내용 협상에 맡기면
 * text/html만 받는 요청에서 오류 응답이 다시 실패한다.
 */
@Slf4j
@Hidden
@RestController
@RequiredArgsConstructor
public class ErrorDispatchController implements ErrorController {

	private final ObjectMapper objectMapper;

	@RequestMapping("/error")
	public void error(HttpServletRequest request, HttpServletResponse response) throws IOException {
		int status = statusOf(request);

		if (status >= 500 && request.getAttribute(RequestDispatcher.ERROR_EXCEPTION) instanceof Throwable cause) {
			log.error("요청 처리 중 컨트롤러 밖에서 난 오류: {}", request.getAttribute(RequestDispatcher.ERROR_REQUEST_URI), cause);
		}

		response.setStatus(status);
		response.setContentType(MediaType.APPLICATION_JSON_VALUE);
		response.setCharacterEncoding(StandardCharsets.UTF_8.name());
		objectMapper.writeValue(response.getWriter(), CommonResponse.error(status, messageOf(status), null));
	}

	private static int statusOf(HttpServletRequest request) {
		if (request.getAttribute(RequestDispatcher.ERROR_STATUS_CODE) instanceof Integer code && code >= 400) {
			return code;
		}
		return HttpStatus.INTERNAL_SERVER_ERROR.value();
	}

	static String messageOf(int status) {
		return switch (status) {
			case 400 -> "잘못된 요청입니다.";
			case 401 -> "인증이 필요합니다.";
			case 403 -> "접근 권한이 없습니다.";
			case 404 -> "요청한 경로를 찾을 수 없습니다.";
			default -> status >= 500 ? "서버 오류가 발생했습니다." : "요청을 처리할 수 없습니다.";
		};
	}
}
