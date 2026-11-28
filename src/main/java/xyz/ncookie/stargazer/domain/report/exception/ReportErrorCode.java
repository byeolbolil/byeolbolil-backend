package xyz.ncookie.stargazer.domain.report.exception;

import org.springframework.http.HttpStatus;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import xyz.ncookie.stargazer.global.exception.ErrorCode;

@Getter
@RequiredArgsConstructor
public enum ReportErrorCode implements ErrorCode {

	NIGHT_OUT_OF_RANGE(HttpStatus.BAD_REQUEST, "후기는 오늘 밤부터 7일 전 밤까지 남길 수 있습니다."),
	SPOT_NOT_REPORTABLE(HttpStatus.BAD_REQUEST, "후기는 열린 관측지에만 남길 수 있습니다."),
	REPORT_NOT_FOUND(HttpStatus.NOT_FOUND, "그 밤에 남긴 후기가 없습니다."),
	;

	private final HttpStatus status;
	private final String message;
}
