package xyz.ncookie.stargazer.domain.report.dto.request;

import java.util.List;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import xyz.ncookie.stargazer.domain.report.entity.ReportCondition;
import xyz.ncookie.stargazer.domain.report.entity.ReportOutcome;

@Schema(description = "관측 후기. 글과 사진은 받지 않고 고르는 것만 받는다")
public record SaveReportRequest(

	@Schema(description = "그 밤이 어땠는지. CLEAR 잘 보였어요, PARTLY 그럭저럭 보였어요, CLOUDED 구름에 가렸어요, "
		+ "NO_ACCESS 들어가지 못했어요", example = "CLEAR", requiredMode = Schema.RequiredMode.REQUIRED)
	@NotNull
	ReportOutcome outcome,

	@Schema(description = "현장 사정. 여럿 고를 수 있고 빼거나 빈 배열이면 없음이다. STREETLIGHTS 가로등이 켜져 있었어요, "
		+ "MANY_CARS 차가 많았어요, ICY_ROAD 길이 얼었어요, RESTROOM_LOCKED 화장실이 잠겨 있었어요",
		example = "[\"STREETLIGHTS\"]")
	List<ReportCondition> conditions
) {
}
