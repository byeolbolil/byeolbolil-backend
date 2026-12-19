package xyz.ncookie.stargazer.domain.feedback.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "받은 피드백")
public record FeedbackCreatedResponse(Long id) {
}
