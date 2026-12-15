package xyz.ncookie.stargazer.domain.report.exception;

import org.springframework.http.HttpStatus;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import xyz.ncookie.stargazer.global.exception.ErrorCode;

@Getter
@RequiredArgsConstructor
public enum ReportErrorCode implements ErrorCode {

	NIGHT_IN_FUTURE(HttpStatus.BAD_REQUEST, "아직 오지 않은 밤에는 후기를 남길 수 없습니다."),
	SPOT_NOT_REPORTABLE(HttpStatus.BAD_REQUEST, "후기는 열린 관측지에만 남길 수 있습니다."),
	REPORT_LOCATION_FIXED(HttpStatus.BAD_REQUEST, "명소 후기의 위치는 바꿀 수 없습니다."),
	NEARBY_CENTER_REQUIRED(HttpStatus.BAD_REQUEST, "spotId나 lat, lon 가운데 하나로 중심을 정해 주세요."),
	INVALID_SPOT_IDS(HttpStatus.BAD_REQUEST, "spotIds는 명소 번호를 쉼표로 구분해 1개에서 50개까지 보내 주세요."),
	REPORT_FORBIDDEN(HttpStatus.FORBIDDEN, "다른 사람의 후기입니다."),
	REPORT_NOT_FOUND(HttpStatus.NOT_FOUND, "그날 밤에 남긴 후기가 없습니다."),
	REPORT_ID_NOT_FOUND(HttpStatus.NOT_FOUND, "없는 후기입니다."),
	DAILY_PLACE_REPORT_LIMIT(HttpStatus.TOO_MANY_REQUESTS, "좌표 후기는 하루 10개까지 남길 수 있습니다."),
	;

	private final HttpStatus status;
	private final String message;
}
