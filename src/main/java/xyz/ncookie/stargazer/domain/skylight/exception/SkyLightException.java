package xyz.ncookie.stargazer.domain.skylight.exception;

import xyz.ncookie.stargazer.global.exception.BaseException;
import xyz.ncookie.stargazer.global.exception.ErrorCode;

public class SkyLightException extends BaseException {

	public SkyLightException(ErrorCode errorCode) {
		super(errorCode);
	}

	public SkyLightException(ErrorCode errorCode, Throwable cause) {
		super(errorCode, cause);
	}
}
