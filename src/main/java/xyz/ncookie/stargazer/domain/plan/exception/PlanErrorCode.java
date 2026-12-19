package xyz.ncookie.stargazer.domain.plan.exception;

import org.springframework.http.HttpStatus;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import xyz.ncookie.stargazer.global.exception.ErrorCode;

@Getter
@RequiredArgsConstructor
public enum PlanErrorCode implements ErrorCode {

	DATE_OUT_OF_RANGE(HttpStatus.BAD_REQUEST, "오늘 밤부터 7일 안의 밤만 정할 수 있어요."),
	PLACE_REQUIRED(HttpStatus.BAD_REQUEST, "명소 ID나 위도, 경도, 이름 가운데 한 가지로 장소를 정해 주세요."),
	FEEDBACK_TOO_EARLY(HttpStatus.BAD_REQUEST, "그날 밤이 시작된 뒤에 남길 수 있어요."),
	PLAN_FORBIDDEN(HttpStatus.FORBIDDEN, "다른 사람의 계획이에요."),
	PLAN_NOT_FOUND(HttpStatus.NOT_FOUND, "없는 계획이에요."),
	PLAN_EXISTS(HttpStatus.CONFLICT, "이날 밤에는 이미 계획이 있어요."),
	FEEDBACK_EXISTS(HttpStatus.CONFLICT, "이 계획의 피드백은 이미 남겼어요."),
	;

	private final HttpStatus status;
	private final String message;
}
