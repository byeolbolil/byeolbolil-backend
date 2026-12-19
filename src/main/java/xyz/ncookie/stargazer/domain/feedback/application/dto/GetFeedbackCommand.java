package xyz.ncookie.stargazer.domain.feedback.application.dto;

import xyz.ncookie.stargazer.domain.feedback.dto.request.GetFeedbackRequest;

public record GetFeedbackCommand(Long adminId, int page, int size) {

	/** 정책: 한 쪽에 기본 20건 */
	private static final int DEFAULT_SIZE = 20;

	public static GetFeedbackCommand from(Long adminId, GetFeedbackRequest request) {
		return new GetFeedbackCommand(adminId,
			request.page() != null ? request.page() : 0,
			request.size() != null ? request.size() : DEFAULT_SIZE);
	}
}
