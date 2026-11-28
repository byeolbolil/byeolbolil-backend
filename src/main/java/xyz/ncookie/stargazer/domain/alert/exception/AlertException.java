package xyz.ncookie.stargazer.domain.alert.exception;

import xyz.ncookie.stargazer.global.exception.BaseException;
import xyz.ncookie.stargazer.global.exception.ErrorCode;

public class AlertException extends BaseException {

	public AlertException(ErrorCode errorCode) {
		super(errorCode);
	}
}
