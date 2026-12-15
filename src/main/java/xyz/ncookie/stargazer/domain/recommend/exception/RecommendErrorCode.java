package xyz.ncookie.stargazer.domain.recommend.exception;

import org.springframework.http.HttpStatus;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import xyz.ncookie.stargazer.global.exception.ErrorCode;

@Getter
@RequiredArgsConstructor
public enum RecommendErrorCode implements ErrorCode {

	DATE_OUT_OF_RANGE(HttpStatus.BAD_REQUEST, "오늘 밤부터 7일 안의 밤만 볼 수 있어요."),
	END_BEFORE_START(HttpStatus.BAD_REQUEST, "마지막 밤은 첫 밤보다 앞설 수 없어요."),
	LOCATION_REQUIRED(HttpStatus.BAD_REQUEST, "볼 명소의 ID나 위치의 위도와 경도를 보내야 합니다."),
	;

	private final HttpStatus status;
	private final String message;
}
