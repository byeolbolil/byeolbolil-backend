package xyz.ncookie.stargazer.domain.report.application.dto;

import java.time.LocalDate;
import java.util.EnumSet;
import java.util.Objects;
import java.util.Set;

import xyz.ncookie.stargazer.domain.report.dto.request.SaveReportRequest;
import xyz.ncookie.stargazer.domain.report.entity.ReportCondition;
import xyz.ncookie.stargazer.domain.report.entity.ReportOutcome;

public record SaveReportCommand(
	Long memberId,
	Long spotId,
	LocalDate nightDate,
	ReportOutcome outcome,
	Set<ReportCondition> conditions,
	String text
) {

	/** 같은 사정을 두 번 보내거나 null이 섞여도 한 번으로 친다. 글은 앞뒤 공백을 떼고, 비었으면 없는 것으로 둔다 */
	public static SaveReportCommand from(Long memberId, Long spotId, LocalDate nightDate, SaveReportRequest request) {
		Set<ReportCondition> conditions = EnumSet.noneOf(ReportCondition.class);
		if (request.conditions() != null) {
			request.conditions().stream().filter(Objects::nonNull).forEach(conditions::add);
		}
		String text = (request.text() == null || request.text().isBlank()) ? null : request.text().strip();
		return new SaveReportCommand(memberId, spotId, nightDate, request.outcome(), conditions, text);
	}
}
