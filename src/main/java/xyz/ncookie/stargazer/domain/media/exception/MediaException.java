package xyz.ncookie.stargazer.domain.media.exception;

import xyz.ncookie.stargazer.global.exception.BaseException;
import xyz.ncookie.stargazer.global.exception.ErrorCode;

public class MediaException extends BaseException {

	public MediaException(ErrorCode errorCode) {
		super(errorCode);
	}

	public MediaException(ErrorCode errorCode, String detailMessage) {
		super(errorCode, detailMessage);
	}
}
