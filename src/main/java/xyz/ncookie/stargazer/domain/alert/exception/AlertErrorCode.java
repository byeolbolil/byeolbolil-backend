package xyz.ncookie.stargazer.domain.alert.exception;

import org.springframework.http.HttpStatus;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import xyz.ncookie.stargazer.global.exception.ErrorCode;

@Getter
@RequiredArgsConstructor
public enum AlertErrorCode implements ErrorCode {

	PUSH_UNAVAILABLE(HttpStatus.SERVICE_UNAVAILABLE, "지금은 알림을 보낼 수 없습니다."),
	UNSUPPORTED_PUSH_SERVICE(HttpStatus.BAD_REQUEST, "지원하지 않는 푸시 서비스입니다."),
	INVALID_SUBSCRIPTION_KEY(HttpStatus.BAD_REQUEST, "구독 키가 올바르지 않습니다."),
	INVALID_MIN_LEVEL(HttpStatus.BAD_REQUEST, "알림 기준은 GOOD이나 STRONG이어야 합니다."),
	SUBSCRIPTION_FORBIDDEN(HttpStatus.FORBIDDEN, "다른 사람의 구독입니다."),
	;

	private final HttpStatus status;
	private final String message;
}
