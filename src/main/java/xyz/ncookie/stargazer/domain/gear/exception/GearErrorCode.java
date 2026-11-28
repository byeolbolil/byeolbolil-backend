package xyz.ncookie.stargazer.domain.gear.exception;

import org.springframework.http.HttpStatus;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import xyz.ncookie.stargazer.global.exception.ErrorCode;

@Getter
@RequiredArgsConstructor
public enum GearErrorCode implements ErrorCode {

	GEAR_SET_NOT_FOUND(HttpStatus.NOT_FOUND, "장비 묶음을 찾을 수 없습니다."),
	GEAR_SET_FORBIDDEN(HttpStatus.FORBIDDEN, "다른 사람의 장비 묶음입니다."),
	GEAR_SET_LIMIT(HttpStatus.BAD_REQUEST, "장비 묶음은 20개까지 저장할 수 있습니다."),
	;

	private final HttpStatus status;
	private final String message;
}
