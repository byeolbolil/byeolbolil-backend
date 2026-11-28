package xyz.ncookie.stargazer.domain.media.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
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
import xyz.ncookie.stargazer.domain.media.application.MediaApplicationService;
import xyz.ncookie.stargazer.domain.media.dto.request.FlagMediaRequest;
import xyz.ncookie.stargazer.domain.media.dto.response.MediaResponse;
import xyz.ncookie.stargazer.global.security.principal.MemberPrincipal;

@Tag(name = "후기 사진", description = "관측 후기에 사진과 영상을 붙이고 신고한다")
@RestController
@RequestMapping("/api/v1/media")
@RequiredArgsConstructor
@SecurityRequirement(name = "bearer-jwt")
public class MediaController {

	private final MediaApplicationService mediaApplicationService;

	@Operation(summary = "올렸다고 알리기", description = "두 파일의 크기와 형식을 확인하고 후기에 붙인다. 이미 붙었으면 그대로 돌려준다")
	@ApiResponses({
		@ApiResponse(responseCode = "200", description = "붙은 사진"),
		@ApiResponse(responseCode = "400", description = "아직 올라가지 않았다(다시 알릴 수 있다), "
			+ "또는 크기나 형식이 달라 지웠다"),
		@ApiResponse(responseCode = "403", description = "다른 사람이 올린 것이다"),
		@ApiResponse(responseCode = "404", description = "없다")
	})
	@PostMapping("/{mediaId}/complete")
	public MediaResponse complete(
		@Parameter(hidden = true) @AuthenticationPrincipal MemberPrincipal principal,
		@Parameter(description = "업로드 주소를 받을 때 온 ID", example = "41") @PathVariable Long mediaId
	) {
		return mediaApplicationService.complete(principal.getMemberId(), mediaId);
	}

	@Operation(summary = "내 사진 지우기", description = "올리는 중인 것도 지울 수 있다")
	@ApiResponses({
		@ApiResponse(responseCode = "200", description = "지웠다"),
		@ApiResponse(responseCode = "403", description = "다른 사람이 올린 것이다"),
		@ApiResponse(responseCode = "404", description = "없다")
	})
	@DeleteMapping("/{mediaId}")
	public ResponseEntity<Void> delete(
		@Parameter(hidden = true) @AuthenticationPrincipal MemberPrincipal principal,
		@Parameter(description = "ID", example = "41") @PathVariable Long mediaId
	) {
		mediaApplicationService.delete(principal.getMemberId(), mediaId);
		return ResponseEntity.ok().build();
	}

	@Operation(summary = "신고하기", description = "관계없는 사진, 광고, 욕설, 불쾌한 사진일 때. 세 건이 쌓이면 가린다. "
		+ "장비나 글이 실제와 다르다는 것으로는 받지 않는다")
	@ApiResponses({
		@ApiResponse(responseCode = "200", description = "받았다"),
		@ApiResponse(responseCode = "400", description = "사유가 없거나 내가 올린 것이다"),
		@ApiResponse(responseCode = "404", description = "없거나 이미 가려졌다"),
		@ApiResponse(responseCode = "409", description = "이미 신고했다")
	})
	@PostMapping("/{mediaId}/flags")
	public ResponseEntity<Void> flag(
		@Parameter(hidden = true) @AuthenticationPrincipal MemberPrincipal principal,
		@Parameter(description = "ID", example = "41") @PathVariable Long mediaId,
		@Valid @RequestBody FlagMediaRequest request
	) {
		mediaApplicationService.flag(principal.getMemberId(), mediaId, request.reason());
		return ResponseEntity.ok().build();
	}
}
