package xyz.ncookie.stargazer.domain.plan.dto.response;

import java.util.List;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "내 계획")
public record PlanListResponse(
	@Schema(description = "오늘 밤과 다가오는 밤의 계획. 날짜순이고 지금 예보로 본 밤이 붙는다")
	List<PlanResponse> plans,
	@Schema(description = "지난 7일 안의 밤 가운데 피드백을 아직 남기지 않았고 건너뛰지도 않은 계획. 날짜순이고 밤은 없다")
	List<PlanResponse> feedbackDue
) {
}
