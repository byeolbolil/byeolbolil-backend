package xyz.ncookie.stargazer.domain.alert.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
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
import xyz.ncookie.stargazer.domain.alert.application.dto.RegisterPushSubscriptionCommand;
import xyz.ncookie.stargazer.domain.alert.dto.request.DeletePushSubscriptionRequest;
import xyz.ncookie.stargazer.domain.alert.dto.request.RegisterPushSubscriptionRequest;
import xyz.ncookie.stargazer.domain.alert.dto.response.PushKeyResponse;
import xyz.ncookie.stargazer.global.security.principal.MemberPrincipal;

@Tag(name = "푸시 구독", description = "좋은 밤 알림을 받을 기기를 등록하고 지운다")
@RestController
@RequestMapping("/api/v1/push")
@RequiredArgsConstructor
public class PushController {

	private final AlertApplicationService alertApplicationService;

	@Operation(summary = "VAPID 공개키", description = "브라우저가 구독할 때 applicationServerKey로 쓴다. 로그인하지 않아도 된다.")
	@ApiResponses({
		@ApiResponse(responseCode = "200", description = "공개키",
			content = @Content(schema = @Schema(implementation = PushKeyResponse.class))),
		@ApiResponse(responseCode = "503", description = "이 서버에는 VAPID 키가 없어 알림을 보낼 수 없다")
	})
	@GetMapping("/key")
	public PushKeyResponse key() {
		return alertApplicationService.publicKey();
	}

	@Operation(summary = "이 기기의 구독 등록",
		description = "같은 endpoint가 이미 있으면 키를 고쳐 쓰고, 다른 사람의 것이었으면 이 사람의 것으로 옮긴다.")
	@ApiResponses({
		@ApiResponse(responseCode = "200", description = "등록했다"),
		@ApiResponse(responseCode = "400", description = "endpoint가 지원하는 푸시 서비스가 아니거나 키가 올바르지 않다"),
		@ApiResponse(responseCode = "401", description = "로그인하지 않았다"),
		@ApiResponse(responseCode = "503", description = "이 서버에는 VAPID 키가 없다")
	})
	@SecurityRequirement(name = "bearer-jwt")
	@PutMapping("/subscriptions")
	public ResponseEntity<Void> register(
		@Parameter(hidden = true) @AuthenticationPrincipal MemberPrincipal principal,
		@Valid @RequestBody RegisterPushSubscriptionRequest request
	) {
		alertApplicationService.register(RegisterPushSubscriptionCommand.from(principal.getMemberId(), request));
		return ResponseEntity.ok().build();
	}

	@Operation(summary = "이 기기의 구독 지우기",
		description = "로그아웃할 때 부른다. 이미 없는 구독이어도 200이다. 다른 사람의 구독은 지울 수 없다.")
	@ApiResponses({
		@ApiResponse(responseCode = "200", description = "지웠거나 이미 없었다"),
		@ApiResponse(responseCode = "401", description = "로그인하지 않았다"),
		@ApiResponse(responseCode = "403", description = "다른 사람의 구독이다"),
		@ApiResponse(responseCode = "503", description = "이 서버에는 VAPID 키가 없다")
	})
	@SecurityRequirement(name = "bearer-jwt")
	@DeleteMapping("/subscriptions")
	public ResponseEntity<Void> unregister(
		@Parameter(hidden = true) @AuthenticationPrincipal MemberPrincipal principal,
		@Valid @RequestBody DeletePushSubscriptionRequest request
	) {
		alertApplicationService.unregister(principal.getMemberId(), request.endpoint());
		return ResponseEntity.ok().build();
	}
}
