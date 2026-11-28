package xyz.ncookie.stargazer.domain.report.dto.response;

import java.util.List;

import io.swagger.v3.oas.annotations.media.Schema;
import xyz.ncookie.stargazer.domain.report.entity.ObservationReport;
import xyz.ncookie.stargazer.domain.report.entity.ReportCondition;
import xyz.ncookie.stargazer.domain.report.entity.ReportOutcome;

@Schema(description = "관측 후기 하나")
public record ReportResponse(

	@Schema(description = "후기 ID. 같은 밤에 고쳐 써도 바뀌지 않는다", example = "12")
	Long reportId,

	@Schema(description = "다녀온 밤이 시작한 날짜", example = "2026-11-28")
	String nightDate,

	@Schema(description = "남긴 사람의 지금 닉네임", example = "별지기")
	String nickname,

	@Schema(description = "그 밤이 어땠는지", example = "CLEAR")
	ReportOutcome outcome,

	@Schema(description = "현장 사정. 없으면 빈 배열", example = "[\"STREETLIGHTS\"]")
	List<ReportCondition> conditions
) {

	public static ReportResponse from(ObservationReport report) {
		return new ReportResponse(
			report.getId(),
			report.getNightDate().toString(),
			report.getMember().getNickname(),
			report.getOutcome(),
			List.copyOf(report.getConditions()));
	}
}
