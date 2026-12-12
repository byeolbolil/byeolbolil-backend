package xyz.ncookie.stargazer.domain.usage.exception;

import xyz.ncookie.stargazer.global.exception.BaseException;
import xyz.ncookie.stargazer.global.exception.ErrorCode;

public class UsageException extends BaseException {

	public UsageException(ErrorCode errorCode) {
		super(errorCode);
	}
}
