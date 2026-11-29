package xyz.ncookie.stargazer.domain.report.application.dto;

import java.time.LocalDate;
import java.util.EnumSet;
import java.util.List;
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
		return new SaveReportCommand(memberId, spotId, nightDate, request.outcome(), conditionsOf(request.conditions()),
			textOf(request.text()));
	}

	/** 좌표 후기와 고치기도 같은 규칙을 쓴다 */
	public static Set<ReportCondition> conditionsOf(List<ReportCondition> requested) {
		Set<ReportCondition> conditions = EnumSet.noneOf(ReportCondition.class);
		if (requested != null) {
			requested.stream().filter(Objects::nonNull).forEach(conditions::add);
		}
		return conditions;
	}

	public static String textOf(String text) {
		return (text == null || text.isBlank()) ? null : text.strip();
	}
}
