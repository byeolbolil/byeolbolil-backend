package xyz.ncookie.stargazer.domain.usage.exception;

import org.springframework.http.HttpStatus;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import xyz.ncookie.stargazer.global.exception.ErrorCode;

@Getter
@RequiredArgsConstructor
public enum UsageErrorCode implements ErrorCode {

	INVALID_RANGE(HttpStatus.BAD_REQUEST, "기간은 시작일부터 366일 안으로 보내야 합니다."),
	;

	private final HttpStatus status;
	private final String message;
}
