package xyz.ncookie.stargazer.domain.media.controller;

import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import xyz.ncookie.stargazer.domain.media.application.MediaApplicationService;
import xyz.ncookie.stargazer.domain.media.dto.response.HiddenMediaResponse;
import xyz.ncookie.stargazer.global.security.principal.MemberPrincipal;

/**
 * 가려진 사진을 관리자가 보고 되살리거나 지운다. 화면은 따로 두지 않고 이 API를 직접 부른다.
 * 액세스 토큰의 역할은 늘 USER라서 관리자인지는 DB의 회원 역할로 본다.
 */
@Tag(name = "후기 사진 관리", description = "관리자 전용 API")
@RestController
@RequestMapping("/api/v1/admin/media")
@RequiredArgsConstructor
@SecurityRequirement(name = "bearer-jwt")
public class MediaAdminController {

	private final MediaApplicationService mediaApplicationService;

	@Operation(summary = "가려진 사진", description = "신고가 쌓여 가려진 것. 늦게 올린 것부터")
	@ApiResponses({
		@ApiResponse(responseCode = "200", description = "가려진 사진"),
		@ApiResponse(responseCode = "403", description = "관리자가 아님")
	})
	@GetMapping("/hidden")
	public List<HiddenMediaResponse> hidden(@Parameter(hidden = true) @AuthenticationPrincipal MemberPrincipal principal) {
		return mediaApplicationService.findHidden(principal.getMemberId());
	}

	@Operation(summary = "되살리기", description = "다시 보이게 하고 쌓인 신고를 비운다")
	@ApiResponses({
		@ApiResponse(responseCode = "200", description = "되살렸다"),
		@ApiResponse(responseCode = "403", description = "관리자가 아님"),
		@ApiResponse(responseCode = "404", description = "없다")
	})
	@PostMapping("/{mediaId}/restore")
	public ResponseEntity<Void> restore(
		@Parameter(hidden = true) @AuthenticationPrincipal MemberPrincipal principal,
		@Parameter(description = "ID", example = "41") @PathVariable Long mediaId
	) {
		mediaApplicationService.restore(principal.getMemberId(), mediaId);
		return ResponseEntity.ok().build();
	}

	@Operation(summary = "지우기", description = "줄과 저장소의 파일을 지운다")
	@ApiResponses({
		@ApiResponse(responseCode = "200", description = "지웠다"),
		@ApiResponse(responseCode = "403", description = "관리자가 아님"),
		@ApiResponse(responseCode = "404", description = "없다")
	})
	@DeleteMapping("/{mediaId}")
	public ResponseEntity<Void> delete(
		@Parameter(hidden = true) @AuthenticationPrincipal MemberPrincipal principal,
		@Parameter(description = "ID", example = "41") @PathVariable Long mediaId
	) {
		mediaApplicationService.deleteByAdmin(principal.getMemberId(), mediaId);
		return ResponseEntity.ok().build();
	}
}
