package xyz.ncookie.stargazer.mcp;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.Comparator;
import java.util.Set;
import java.util.function.Supplier;
import java.util.stream.Collectors;

import org.springframework.stereotype.Component;

import io.modelcontextprotocol.spec.McpSchema.CallToolResult;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import tools.jackson.databind.ObjectMapper;
import xyz.ncookie.stargazer.domain.usage.application.UsageApplicationService;
import xyz.ncookie.stargazer.global.exception.BaseException;

/**
 * MCP 도구들이 함께 쓰는 입력 검사와 결과 만들기.
 *
 * 도구는 컨트롤러처럼 REST의 요청 레코드를 만들어 같은 Bean Validation 규칙으로 검사한다. 잘못된 입력과 서비스의 예외는
 * HTTP 오류가 아니라 isError가 참인 도구 결과로 돌려주고, 그 글에는 화면과 같은 한국어 문구만 담는다. 모델이 그 문구를
 * 사람에게 그대로 옮길 수 있게 하려는 것이다. Spring AI가 예외를 결과로 바꿀 때는 같은 문구를 두 번 적어서 직접 만든다.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class McpToolSupport {

	static final String UNEXPECTED_ERROR = "지금은 답할 수 없어요. 잠시 뒤에 다시 시도해 주세요.";

	private final Validator validator;
	private final ObjectMapper objectMapper;
	private final UsageApplicationService usageApplicationService;

	/**
	 * 결과를 JSON 글로 담는다. 실패하면 오류 결과가 된다. 성공이든 오류든 그 도구의 호출을 하루 집계에 하나 센다.
	 * 세지 못해도 도구의 결과는 그대로 돌려준다.
	 */
	public CallToolResult run(String toolName, Supplier<?> work) {
		count(toolName);
		try {
			return CallToolResult.builder().addTextContent(objectMapper.writeValueAsString(work.get())).build();
		} catch (InvalidArgumentException e) {
			return error(e.getMessage());
		} catch (BaseException e) {
			return error(e.getErrorCode().getMessage());
		} catch (RuntimeException e) {
			log.error("MCP 도구를 처리하지 못했습니다.", e);
			return error(UNEXPECTED_ERROR);
		}
	}

	/** 요청 레코드를 REST와 같은 규칙으로 검사한다. 어긋난 항목이 있으면 그 문구를 모아 실패시킨다 */
	public <T> T validated(T request) {
		Set<ConstraintViolation<T>> violations = validator.validate(request);
		if (!violations.isEmpty()) {
			throw new InvalidArgumentException(violations.stream()
				.sorted(Comparator.comparing(violation -> violation.getPropertyPath().toString()))
				.map(ConstraintViolation::getMessage)
				.distinct()
				.collect(Collectors.joining(" ")));
		}
		return request;
	}

	/** yyyy-MM-dd. 비어 있으면 null */
	public LocalDate date(String value) {
		if (value == null || value.isBlank()) {
			return null;
		}
		try {
			return LocalDate.parse(value.trim());
		} catch (DateTimeParseException e) {
			throw new InvalidArgumentException("날짜는 yyyy-MM-dd 형식으로 보내야 합니다.");
		}
	}

	/** 도구에만 있는 인자의 범위 검사 */
	public void require(boolean condition, String message) {
		if (!condition) {
			throw new InvalidArgumentException(message);
		}
	}

	private void count(String toolName) {
		try {
			usageApplicationService.recordMcpToolCall(toolName);
		} catch (RuntimeException e) {
			log.warn("MCP 도구 호출을 세지 못했습니다. tool={}", toolName, e);
		}
	}

	private static CallToolResult error(String message) {
		return CallToolResult.builder().isError(true).addTextContent(message).build();
	}

	/** 사람에게 그대로 보여 줄 문구를 담은 입력 오류 */
	static class InvalidArgumentException extends RuntimeException {
		InvalidArgumentException(String message) {
			super(message);
		}
	}
}
