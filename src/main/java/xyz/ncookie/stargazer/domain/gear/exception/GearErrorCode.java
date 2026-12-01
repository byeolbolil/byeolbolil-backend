package xyz.ncookie.stargazer.domain.gear.exception;

import org.springframework.http.HttpStatus;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import xyz.ncookie.stargazer.global.exception.ErrorCode;

@Getter
@RequiredArgsConstructor
public enum GearErrorCode implements ErrorCode {

	GEAR_SET_NOT_FOUND(HttpStatus.NOT_FOUND, "없는 장비예요."),
	GEAR_SET_FORBIDDEN(HttpStatus.FORBIDDEN, "다른 사람의 장비예요."),
	GEAR_SET_LIMIT(HttpStatus.BAD_REQUEST, "장비는 20개까지 저장할 수 있어요."),
	;

	private final HttpStatus status;
	private final String message;
}
