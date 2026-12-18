package xyz.ncookie.stargazer.domain.skylight.exception;

import org.springframework.http.HttpStatus;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import xyz.ncookie.stargazer.global.exception.ErrorCode;

@Getter
@RequiredArgsConstructor
public enum SkyLightErrorCode implements ErrorCode {

	UNSUPPORTED_AREA(HttpStatus.BAD_REQUEST, "지금은 한국 안의 위치만 볼 수 있어요."),
	NO_SKY_DATA(HttpStatus.BAD_REQUEST, "이 위치는 하늘 밝기 자료가 없어요."),
	SKY_DATA_UNAVAILABLE(HttpStatus.SERVICE_UNAVAILABLE, "하늘 밝기를 불러오지 못했어요. 잠시 뒤에 다시 시도해 주세요."),
	;

	private final HttpStatus status;
	private final String message;
}
