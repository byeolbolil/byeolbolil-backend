package xyz.ncookie.stargazer.domain.plan.application.dto;

import xyz.ncookie.stargazer.domain.feedback.model.PlanAnswer;
import xyz.ncookie.stargazer.domain.plan.dto.request.SubmitPlanFeedbackRequest;

public record SubmitPlanFeedbackCommand(Long memberId, Long planId, PlanAnswer answer) {

	public static SubmitPlanFeedbackCommand from(Long memberId, Long planId, SubmitPlanFeedbackRequest request) {
		return new SubmitPlanFeedbackCommand(memberId, planId, new PlanAnswer(request.went(), request.matched(),
			request.reasons(), request.missedReason(), request.comment()));
	}
}
