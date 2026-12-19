package xyz.ncookie.stargazer.domain.feedback.controller;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import xyz.ncookie.stargazer.domain.feedback.application.FeedbackApplicationService;
import xyz.ncookie.stargazer.domain.feedback.application.dto.GetFeedbackCommand;
import xyz.ncookie.stargazer.domain.feedback.dto.request.GetFeedbackRequest;
import xyz.ncookie.stargazer.domain.feedback.dto.response.FeedbackPageResponse;
import xyz.ncookie.stargazer.global.security.principal.MemberPrincipal;

@Tag(name = "피드백", description = "관리자 전용 API")
@RestController
@RequestMapping("/api/v1/admin/feedback")
@RequiredArgsConstructor
@SecurityRequirement(name = "bearer-jwt")
public class FeedbackAdminController {

	private final FeedbackApplicationService feedbackApplicationService;

	@Operation(summary = "피드백 목록", description = "계획에서 온 것과 일반 의견을 함께, 새것부터 돌려준다.")
	@ApiResponses({
		@ApiResponse(responseCode = "200", description = "한 쪽"),
		@ApiResponse(responseCode = "400", description = "page나 size가 범위 밖"),
		@ApiResponse(responseCode = "403", description = "관리자가 아님")
	})
	@GetMapping
	public FeedbackPageResponse list(
		@Parameter(hidden = true) @AuthenticationPrincipal MemberPrincipal principal,
		@Valid @ModelAttribute GetFeedbackRequest request
	) {
		return feedbackApplicationService.list(GetFeedbackCommand.from(principal.getMemberId(), request));
	}
}
