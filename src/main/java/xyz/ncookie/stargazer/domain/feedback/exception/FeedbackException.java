package xyz.ncookie.stargazer.domain.feedback.exception;

import xyz.ncookie.stargazer.global.exception.BaseException;
import xyz.ncookie.stargazer.global.exception.ErrorCode;

public class FeedbackException extends BaseException {

	public FeedbackException(ErrorCode errorCode) {
		super(errorCode);
	}
}
