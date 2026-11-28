package xyz.ncookie.stargazer.domain.gear.exception;

import xyz.ncookie.stargazer.global.exception.BaseException;
import xyz.ncookie.stargazer.global.exception.ErrorCode;

public class GearException extends BaseException {

	public GearException(ErrorCode errorCode) {
		super(errorCode);
	}

	public GearException(ErrorCode errorCode, String detailMessage) {
		super(errorCode, detailMessage);
	}
}
