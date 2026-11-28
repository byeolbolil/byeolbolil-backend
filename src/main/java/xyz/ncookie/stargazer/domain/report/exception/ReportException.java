package xyz.ncookie.stargazer.domain.report.exception;

import xyz.ncookie.stargazer.global.exception.BaseException;
import xyz.ncookie.stargazer.global.exception.ErrorCode;

public class ReportException extends BaseException {

	public ReportException(ErrorCode errorCode) {
		super(errorCode);
	}

	public ReportException(ErrorCode errorCode, String detailMessage) {
		super(errorCode, detailMessage);
	}
}
