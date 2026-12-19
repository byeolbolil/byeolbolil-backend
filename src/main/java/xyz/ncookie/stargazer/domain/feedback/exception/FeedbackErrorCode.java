package xyz.ncookie.stargazer.domain.feedback.exception;

import org.springframework.http.HttpStatus;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import xyz.ncookie.stargazer.global.exception.ErrorCode;

@Getter
@RequiredArgsConstructor
public enum FeedbackErrorCode implements ErrorCode {

	MATCHED_REQUIRED(HttpStatus.BAD_REQUEST, "다녀왔다면 앱과 같았는지 골라 주세요."),
	REASONS_REQUIRED(HttpStatus.BAD_REQUEST, "앱과 달랐던 점을 하나 이상 골라 주세요."),
	MISSED_REASON_REQUIRED(HttpStatus.BAD_REQUEST, "가지 않은 까닭을 골라 주세요."),
	ANSWER_MISMATCH(HttpStatus.BAD_REQUEST, "다녀왔는지와 고른 답이 맞지 않아요."),
	TOO_MANY_FEEDBACK(HttpStatus.TOO_MANY_REQUESTS, "의견을 너무 자주 보냈어요. 잠시 뒤에 다시 시도해 주세요."),
	;

	private final HttpStatus status;
	private final String message;
}
