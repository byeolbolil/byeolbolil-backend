package xyz.ncookie.stargazer.domain.alert.controller;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import xyz.ncookie.stargazer.domain.alert.application.AlertApplicationService;
import xyz.ncookie.stargazer.domain.alert.application.dto.UpdateAlertSettingCommand;
import xyz.ncookie.stargazer.domain.alert.dto.request.UpdateAlertSettingRequest;
import xyz.ncookie.stargazer.domain.alert.dto.response.AlertSettingResponse;
import xyz.ncookie.stargazer.global.security.principal.MemberPrincipal;

@Tag(name = "좋은 밤 알림", description = "저장한 장소에 별 보기 좋은 밤이 오면 받는 알림의 설정")
@RestController
@RequestMapping("/api/v1/alerts/settings")
@RequiredArgsConstructor
public class AlertSettingController {

	private final AlertApplicationService alertApplicationService;

	@Operation(summary = "알림 설정", description = "한 번도 설정하지 않았으면 꺼져 있고 기본값이다.")
	@ApiResponses({
		@ApiResponse(responseCode = "200", description = "설정",
			content = @Content(schema = @Schema(implementation = AlertSettingResponse.class))),
		@ApiResponse(responseCode = "401", description = "로그인하지 않았다")
	})
	@SecurityRequirement(name = "bearer-jwt")
	@GetMapping
	public AlertSettingResponse get(@Parameter(hidden = true) @AuthenticationPrincipal MemberPrincipal principal) {
		return alertApplicationService.getSetting(principal.getMemberId());
	}

	@Operation(summary = "알림 설정 바꾸기",
		description = "꺼져 있다가 켜면 등록한 모든 기기에 확인 알림을 한 건 보낸다. 빠진 값은 기본값(GOOD, 3시간, 02:00)이다.")
	@ApiResponses({
		@ApiResponse(responseCode = "200", description = "바꾼 설정",
			content = @Content(schema = @Schema(implementation = AlertSettingResponse.class))),
		@ApiResponse(responseCode = "400", description = "enabled가 없거나, 기준 등급이 GOOD과 STRONG이 아니거나, 값이 범위 밖이다"),
		@ApiResponse(responseCode = "401", description = "로그인하지 않았다")
	})
	@SecurityRequirement(name = "bearer-jwt")
	@PutMapping
	public AlertSettingResponse update(
		@Parameter(hidden = true) @AuthenticationPrincipal MemberPrincipal principal,
		@Valid @RequestBody UpdateAlertSettingRequest request
	) {
		return alertApplicationService.updateSetting(UpdateAlertSettingCommand.from(principal.getMemberId(), request));
	}
}
