package xyz.ncookie.stargazer.domain.report.application.dto;

import java.time.LocalDate;
import java.util.Set;

import xyz.ncookie.stargazer.domain.report.dto.request.CreatePlaceReportRequest;
import xyz.ncookie.stargazer.domain.report.entity.ReportCondition;
import xyz.ncookie.stargazer.domain.report.entity.ReportOutcome;

public record SavePlaceReportCommand(
	Long memberId,
	double latitude,
	double longitude,
	LocalDate nightDate,
	ReportOutcome outcome,
	Set<ReportCondition> conditions,
	String text,
	boolean locationPublic
) {

	/** 공개 여부를 빼면 공개하지 않는다 */
	public static SavePlaceReportCommand from(Long memberId, CreatePlaceReportRequest request) {
		return new SavePlaceReportCommand(memberId, request.latitude(), request.longitude(), request.nightDate(),
			request.outcome(), SaveReportCommand.conditionsOf(request.conditions()),
			SaveReportCommand.textOf(request.text()), Boolean.TRUE.equals(request.locationPublic()));
	}
}
