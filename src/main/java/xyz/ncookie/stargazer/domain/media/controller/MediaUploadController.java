package xyz.ncookie.stargazer.domain.media.controller;

import java.time.LocalDate;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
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
import xyz.ncookie.stargazer.domain.media.application.dto.CreateMediaUploadCommand;
import xyz.ncookie.stargazer.domain.media.dto.request.CreateMediaUploadRequest;
import xyz.ncookie.stargazer.domain.media.dto.response.MediaUploadResponse;
import xyz.ncookie.stargazer.global.security.principal.MemberPrincipal;

@Tag(name = "후기 사진", description = "관측 후기에 사진과 영상을 붙이고 신고한다")
@RestController
@RequiredArgsConstructor
public class MediaUploadController {

	private final MediaApplicationService mediaApplicationService;

	@Operation(
		summary = "사진이나 영상 올릴 주소 받기",
		description = "그 밤에 내가 남긴 후기에 붙일 자리를 만들고 한 번 쓰는 업로드 주소 둘(본 파일, 작은 사진)을 준다. "
			+ "두 파일을 PUT 한 뒤 POST /api/v1/media/{mediaId}/complete 로 알린다. "
			+ "후기 하나에 세 개, 한 사람이 하루 사진 20장과 영상 다섯 개까지다."
	)
	@ApiResponses({
		@ApiResponse(responseCode = "200", description = "업로드 주소"),
		@ApiResponse(responseCode = "400", description = "형식, 크기, 길이가 맞지 않거나 이미 세 개다"),
		@ApiResponse(responseCode = "401", description = "로그인하지 않았다"),
		@ApiResponse(responseCode = "403", description = "다른 사람의 장비 묶음이다"),
		@ApiResponse(responseCode = "404", description = "그 밤에 남긴 후기가 없다"),
		@ApiResponse(responseCode = "429", description = "오늘 올릴 수 있는 수를 넘었다"),
		@ApiResponse(responseCode = "503", description = "저장소가 꺼져 있다")
	})
	@SecurityRequirement(name = "bearer-jwt")
	@PostMapping("/api/v1/spots/{spotId}/reports/{nightDate}/media")
	public MediaUploadResponse createUpload(
		@Parameter(hidden = true) @AuthenticationPrincipal MemberPrincipal principal,
		@Parameter(description = "명소 ID", example = "1") @PathVariable Long spotId,
		@Parameter(description = "다녀온 밤이 시작한 날짜", example = "2026-11-28")
		@PathVariable @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate nightDate,
		@Valid @RequestBody CreateMediaUploadRequest request
	) {
		return mediaApplicationService.createUpload(
			CreateMediaUploadCommand.from(principal.getMemberId(), spotId, nightDate, request));
	}

	@Operation(
		summary = "후기 ID로 사진이나 영상 올릴 주소 받기",
		description = "내 후기 하나에 붙일 자리를 만든다. 좌표 후기는 이쪽으로 붙이고, 명소 후기도 된다. "
			+ "나머지는 명소와 밤으로 고르는 것과 같다."
	)
	@ApiResponses({
		@ApiResponse(responseCode = "200", description = "업로드 주소"),
		@ApiResponse(responseCode = "400", description = "형식, 크기, 길이가 맞지 않거나 이미 세 개다"),
		@ApiResponse(responseCode = "401", description = "로그인하지 않았다"),
		@ApiResponse(responseCode = "403", description = "다른 사람의 후기나 장비 묶음이다"),
		@ApiResponse(responseCode = "404", description = "없는 후기다"),
		@ApiResponse(responseCode = "429", description = "오늘 올릴 수 있는 수를 넘었다"),
		@ApiResponse(responseCode = "503", description = "저장소가 꺼져 있다")
	})
	@SecurityRequirement(name = "bearer-jwt")
	@PostMapping("/api/v1/reports/{reportId}/media")
	public MediaUploadResponse createUploadForReport(
		@Parameter(hidden = true) @AuthenticationPrincipal MemberPrincipal principal,
		@Parameter(description = "후기 ID", example = "12") @PathVariable Long reportId,
		@Valid @RequestBody CreateMediaUploadRequest request
	) {
		return mediaApplicationService.createUpload(
			CreateMediaUploadCommand.forReport(principal.getMemberId(), reportId, request));
	}
}
