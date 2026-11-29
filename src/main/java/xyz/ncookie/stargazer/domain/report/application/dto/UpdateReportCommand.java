package xyz.ncookie.stargazer.domain.report.application.dto;

import java.util.Set;

import xyz.ncookie.stargazer.domain.report.dto.request.UpdateReportRequest;
import xyz.ncookie.stargazer.domain.report.entity.ReportCondition;
import xyz.ncookie.stargazer.domain.report.entity.ReportOutcome;

/** 위치와 공개 여부는 null이면 그대로 둔다 */
public record UpdateReportCommand(
	Long memberId,
	Long reportId,
	ReportOutcome outcome,
	Set<ReportCondition> conditions,
	String text,
	Boolean locationPublic,
	Double latitude,
	Double longitude
) {

	public static UpdateReportCommand from(Long memberId, Long reportId, UpdateReportRequest request) {
		return new UpdateReportCommand(memberId, reportId, request.outcome(),
			SaveReportCommand.conditionsOf(request.conditions()), SaveReportCommand.textOf(request.text()),
			request.locationPublic(), request.latitude(), request.longitude());
	}

	public boolean moves() {
		return latitude != null && longitude != null;
	}

	/** 좌표 후기에만 보낼 수 있는 것을 보냈는지 */
	public boolean touchesLocation() {
		return moves() || locationPublic != null;
	}
}
