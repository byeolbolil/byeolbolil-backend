package xyz.ncookie.stargazer.domain.feedback.controller;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import xyz.ncookie.stargazer.domain.feedback.application.FeedbackApplicationService;
import xyz.ncookie.stargazer.domain.feedback.application.dto.SubmitFeedbackCommand;
import xyz.ncookie.stargazer.domain.feedback.dto.request.SubmitFeedbackRequest;
import xyz.ncookie.stargazer.domain.feedback.dto.response.FeedbackCreatedResponse;
import xyz.ncookie.stargazer.mcp.ClientAddress;

@Tag(name = "피드백", description = "앱에 남기는 의견. 지금은 관리자만 읽는다")
@RestController
@RequestMapping("/api/v1/feedback")
@RequiredArgsConstructor
public class FeedbackController {

	private final FeedbackApplicationService feedbackApplicationService;

	@Operation(summary = "의견 보내기",
		description = "로그인하지 않아도 보낼 수 있다. 회원과 주소는 저장하지 않는다. 한 주소에서 한 시간에 5건까지다.")
	@ApiResponses({
		@ApiResponse(responseCode = "201", description = "받았다"),
		@ApiResponse(responseCode = "400", description = "갈래가 없거나 의견이 비었거나 너무 길다"),
		@ApiResponse(responseCode = "429", description = "너무 자주 보냈다")
	})
	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	public FeedbackCreatedResponse submit(HttpServletRequest httpRequest, @Valid @RequestBody SubmitFeedbackRequest request) {
		return feedbackApplicationService.submit(SubmitFeedbackCommand.from(ClientAddress.of(httpRequest), request));
	}
}
