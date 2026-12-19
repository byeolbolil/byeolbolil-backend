package xyz.ncookie.stargazer.domain.feedback.application.dto;

import xyz.ncookie.stargazer.domain.feedback.dto.request.SubmitFeedbackRequest;
import xyz.ncookie.stargazer.domain.feedback.entity.FeedbackCategory;

/**
 * @param client 보낸 쪽의 주소. 상한을 셀 때만 쓰고 저장하지 않는다
 */
public record SubmitFeedbackCommand(String client, FeedbackCategory category, String comment, String path) {

	public static SubmitFeedbackCommand from(String client, SubmitFeedbackRequest request) {
		return new SubmitFeedbackCommand(client, request.category(), request.comment(), request.path());
	}
}
