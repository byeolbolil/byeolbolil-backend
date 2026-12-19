package xyz.ncookie.stargazer.domain.plan.controller;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import xyz.ncookie.stargazer.domain.plan.application.PlanApplicationService;
import xyz.ncookie.stargazer.domain.plan.application.dto.CreatePlanCommand;
import xyz.ncookie.stargazer.domain.plan.application.dto.SubmitPlanFeedbackCommand;
import xyz.ncookie.stargazer.domain.plan.application.dto.UpdatePlanCommand;
import xyz.ncookie.stargazer.domain.plan.dto.request.CreatePlanRequest;
import xyz.ncookie.stargazer.domain.plan.dto.request.SubmitPlanFeedbackRequest;
import xyz.ncookie.stargazer.domain.plan.dto.request.UpdatePlanRequest;
import xyz.ncookie.stargazer.domain.plan.dto.response.PlanListResponse;
import xyz.ncookie.stargazer.domain.plan.dto.response.PlanResponse;
import xyz.ncookie.stargazer.global.security.principal.MemberPrincipal;

@Tag(name = "밤 계획", description = "이날 밤 이곳에 가기로 정해 두면 예보가 바뀔 때 알려 주고, 다녀온 뒤 피드백을 묻는다")
@RestController
@RequestMapping("/api/v1/plans")
@RequiredArgsConstructor
@SecurityRequirement(name = "bearer-jwt")
public class PlanController {

	private final PlanApplicationService planApplicationService;

	@Operation(summary = "계획 만들기", description = "한 밤에 계획은 하나다. 그때의 평가를 알려 준 것으로 적는다.")
	@ApiResponses({
		@ApiResponse(responseCode = "201", description = "만든 계획"),
		@ApiResponse(responseCode = "400", description = "날짜가 범위 밖이거나 장소를 두 가지로 보냈거나 하나도 보내지 않았다"),
		@ApiResponse(responseCode = "401", description = "로그인하지 않았다"),
		@ApiResponse(responseCode = "404", description = "없는 명소"),
		@ApiResponse(responseCode = "409", description = "그 밤에 이미 계획이 있다")
	})
	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	public PlanResponse create(
		@Parameter(hidden = true) @AuthenticationPrincipal MemberPrincipal principal,
		@Valid @RequestBody CreatePlanRequest request
	) {
		return planApplicationService.create(CreatePlanCommand.from(principal.getMemberId(), request));
	}

	@Operation(summary = "내 계획", description = "다가오는 계획과, 지난 7일 안에서 피드백을 기다리는 계획")
	@GetMapping
	public PlanListResponse list(@Parameter(hidden = true) @AuthenticationPrincipal MemberPrincipal principal) {
		return planApplicationService.list(principal.getMemberId());
	}

	@Operation(summary = "계획 하나", description = "더 좋은 밤과 그 밤의 더 좋은 곳(alternatives)을 함께 준다")
	@ApiResponses({
		@ApiResponse(responseCode = "200", description = "계획"),
		@ApiResponse(responseCode = "403", description = "다른 사람의 계획"),
		@ApiResponse(responseCode = "404", description = "없거나 취소한 계획")
	})
	@GetMapping("/{planId}")
	public PlanResponse get(
		@Parameter(hidden = true) @AuthenticationPrincipal MemberPrincipal principal,
		@PathVariable Long planId
	) {
		return planApplicationService.get(principal.getMemberId(), planId);
	}

	@Operation(summary = "계획 고치기", description = "날짜나 장소를 바꾸면 알림의 기준을 새 평가로 다시 잡는다")
	@ApiResponses({
		@ApiResponse(responseCode = "200", description = "고친 계획"),
		@ApiResponse(responseCode = "400", description = "날짜가 범위 밖이거나 장소를 두 가지로 보냈다"),
		@ApiResponse(responseCode = "403", description = "다른 사람의 계획"),
		@ApiResponse(responseCode = "404", description = "없거나 취소한 계획, 없는 명소"),
		@ApiResponse(responseCode = "409", description = "바꾼 날짜에 이미 계획이 있다")
	})
	@PatchMapping("/{planId}")
	public PlanResponse update(
		@Parameter(hidden = true) @AuthenticationPrincipal MemberPrincipal principal,
		@PathVariable Long planId,
		@Valid @RequestBody UpdatePlanRequest request
	) {
		return planApplicationService.update(UpdatePlanCommand.from(principal.getMemberId(), planId, request));
	}

	@Operation(summary = "계획 취소", description = "취소한 계획은 목록과 알림에서 빠진다")
	@DeleteMapping("/{planId}")
	public void cancel(
		@Parameter(hidden = true) @AuthenticationPrincipal MemberPrincipal principal,
		@PathVariable Long planId
	) {
		planApplicationService.cancel(principal.getMemberId(), planId);
	}

	@Operation(summary = "피드백 남기기",
		description = "그날 밤 18:00부터 남길 수 있다. 회원을 가리키지 않는 줄로 저장되고, 나중에 익명으로 공개될 수 있다.")
	@ApiResponses({
		@ApiResponse(responseCode = "201", description = "피드백이 붙은 계획"),
		@ApiResponse(responseCode = "400", description = "아직 밤이 시작하지 않았거나 고른 답이 맞지 않는다"),
		@ApiResponse(responseCode = "409", description = "이미 남겼다")
	})
	@PostMapping("/{planId}/feedback")
	@ResponseStatus(HttpStatus.CREATED)
	public PlanResponse submitFeedback(
		@Parameter(hidden = true) @AuthenticationPrincipal MemberPrincipal principal,
		@PathVariable Long planId,
		@Valid @RequestBody SubmitPlanFeedbackRequest request
	) {
		return planApplicationService.submitFeedback(
			SubmitPlanFeedbackCommand.from(principal.getMemberId(), planId, request));
	}

	@Operation(summary = "피드백 건너뛰기", description = "이 계획은 다시 묻지 않는다")
	@PostMapping("/{planId}/feedback/skip")
	public PlanResponse skipFeedback(
		@Parameter(hidden = true) @AuthenticationPrincipal MemberPrincipal principal,
		@PathVariable Long planId
	) {
		return planApplicationService.skipFeedback(principal.getMemberId(), planId);
	}
}
