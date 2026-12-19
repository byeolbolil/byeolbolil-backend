package xyz.ncookie.stargazer.domain.plan.exception;

import xyz.ncookie.stargazer.global.exception.BaseException;
import xyz.ncookie.stargazer.global.exception.ErrorCode;

public class PlanException extends BaseException {

	public PlanException(ErrorCode errorCode) {
		super(errorCode);
	}
}
