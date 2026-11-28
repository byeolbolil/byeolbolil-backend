package xyz.ncookie.stargazer.domain.report.dto.request;

import java.util.List;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import xyz.ncookie.stargazer.domain.report.entity.ObservationReport;
import xyz.ncookie.stargazer.domain.report.entity.ReportCondition;
import xyz.ncookie.stargazer.domain.report.entity.ReportOutcome;

@Schema(description = "관측 후기. 고른 것과, 사진을 붙일 때 함께 적는 글")
public record SaveReportRequest(

	@Schema(description = "그 밤이 어땠는지. CLEAR 잘 보였어요, PARTLY 그럭저럭 보였어요, CLOUDED 구름에 가렸어요, "
		+ "NO_ACCESS 들어가지 못했어요", example = "CLEAR", requiredMode = Schema.RequiredMode.REQUIRED)
	@NotNull
	ReportOutcome outcome,

	@Schema(description = "현장 사정. 여럿 고를 수 있고 빼거나 빈 배열이면 없음이다. STREETLIGHTS 가로등이 켜져 있었어요, "
		+ "MANY_CARS 차가 많았어요, ICY_ROAD 길이 얼었어요, RESTROOM_LOCKED 화장실이 잠겨 있었어요",
		example = "[\"STREETLIGHTS\"]")
	List<ReportCondition> conditions,

	@Schema(description = "사진을 붙일 때 함께 적는 글. 2000자까지. 빼거나 비우면 글이 없어진다. "
		+ "사진이 보이는 동안에만 남에게 보인다", example = "주차장 왼쪽 끝이 가장 어두웠어요")
	@Size(max = ObservationReport.TEXT_MAX)
	String text
) {
}
