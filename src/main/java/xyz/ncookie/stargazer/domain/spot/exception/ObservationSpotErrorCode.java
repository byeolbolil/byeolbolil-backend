package xyz.ncookie.stargazer.domain.spot.exception;

import org.springframework.http.HttpStatus;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import xyz.ncookie.stargazer.global.exception.ErrorCode;

@Getter
@RequiredArgsConstructor
public enum ObservationSpotErrorCode implements ErrorCode {

	SPOT_NOT_FOUND(HttpStatus.NOT_FOUND, "없는 명소입니다.")
	;

	private final HttpStatus status;
	private final String message;
}
