package xyz.ncookie.stargazer.domain.weather.exception;

import org.springframework.http.HttpStatus;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import xyz.ncookie.stargazer.global.exception.ErrorCode;

@Getter
@RequiredArgsConstructor
public enum WeatherErrorCode implements ErrorCode {

	FORECAST_UNAVAILABLE(HttpStatus.SERVICE_UNAVAILABLE, "날씨 예보를 불러오지 못했어요. 잠시 뒤에 다시 시도해 주세요."),
	;

	private final HttpStatus status;
	private final String message;
}
