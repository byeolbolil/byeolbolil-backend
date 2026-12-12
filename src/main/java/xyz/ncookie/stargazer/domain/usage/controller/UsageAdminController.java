package xyz.ncookie.stargazer.domain.usage.controller;

import java.util.List;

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
import xyz.ncookie.stargazer.domain.usage.application.UsageApplicationService;
import xyz.ncookie.stargazer.domain.usage.application.dto.GetUsageCommand;
import xyz.ncookie.stargazer.domain.usage.dto.request.GetUsageRequest;
import xyz.ncookie.stargazer.domain.usage.dto.response.UsageDailyResponse;
import xyz.ncookie.stargazer.global.security.principal.MemberPrincipal;

/**
 * 하루 집계를 관리자가 읽는다. 화면은 따로 두지 않고 이 API를 직접 부른다.
 */
@Tag(name = "이용 집계", description = "관리자 전용 API")
@RestController
@RequestMapping("/api/v1/admin/usage")
@RequiredArgsConstructor
@SecurityRequirement(name = "bearer-jwt")
public class UsageAdminController {

	private final UsageApplicationService usageApplicationService;

	@Operation(summary = "하루 집계", description = "from부터 to까지(둘 다 포함, 366일 안) 날짜, 종류, 이름 순으로 돌려준다")
	@ApiResponses({
		@ApiResponse(responseCode = "200", description = "집계"),
		@ApiResponse(responseCode = "400", description = "기간이 틀림"),
		@ApiResponse(responseCode = "403", description = "관리자가 아님")
	})
	@GetMapping
	public List<UsageDailyResponse> daily(
		@Parameter(hidden = true) @AuthenticationPrincipal MemberPrincipal principal,
		@Valid @ModelAttribute GetUsageRequest request
	) {
		return usageApplicationService.daily(GetUsageCommand.from(principal.getMemberId(), request));
	}
}
