package xyz.ncookie.stargazer.domain.skylight.exception;

import org.springframework.http.HttpStatus;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import xyz.ncookie.stargazer.global.exception.ErrorCode;

@Getter
@RequiredArgsConstructor
public enum SkyLightErrorCode implements ErrorCode {

	UNSUPPORTED_AREA(HttpStatus.BAD_REQUEST, "지금은 한국 안의 위치만 볼 수 있습니다."),
	;

	private final HttpStatus status;
	private final String message;
}
