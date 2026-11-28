package xyz.ncookie.stargazer.domain.gear.controller;

import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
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
import xyz.ncookie.stargazer.domain.gear.application.GearApplicationService;
import xyz.ncookie.stargazer.domain.gear.application.dto.SaveGearSetCommand;
import xyz.ncookie.stargazer.domain.gear.dto.request.SaveGearSetRequest;
import xyz.ncookie.stargazer.domain.gear.dto.response.GearSetResponse;
import xyz.ncookie.stargazer.global.security.principal.MemberPrincipal;

@Tag(name = "장비 묶음", description = "사진을 올릴 때 고르는 내 장비 묶음")
@RestController
@RequestMapping("/api/v1/members/me/gear-sets")
@RequiredArgsConstructor
@SecurityRequirement(name = "bearer-jwt")
public class GearSetController {

	private final GearApplicationService gearApplicationService;

	@Operation(summary = "내 장비 묶음", description = "저장한 순서대로 준다")
	@GetMapping
	public List<GearSetResponse> list(@Parameter(hidden = true) @AuthenticationPrincipal MemberPrincipal principal) {
		return gearApplicationService.findMine(principal.getMemberId());
	}

	@Operation(summary = "장비 묶음 만들기", description = "한 사람이 20개까지 저장한다")
	@ApiResponses({
		@ApiResponse(responseCode = "200", description = "만든 묶음"),
		@ApiResponse(responseCode = "400", description = "이름이 비었거나 칸이 40자를 넘는다. 이미 20개다")
	})
	@PostMapping
	public GearSetResponse create(
		@Parameter(hidden = true) @AuthenticationPrincipal MemberPrincipal principal,
		@Valid @RequestBody SaveGearSetRequest request
	) {
		return gearApplicationService.create(SaveGearSetCommand.from(principal.getMemberId(), request));
	}

	@Operation(summary = "장비 묶음 고치기", description = "이미 올린 사진의 장비 표시는 바뀌지 않는다")
	@ApiResponses({
		@ApiResponse(responseCode = "200", description = "고친 묶음"),
		@ApiResponse(responseCode = "403", description = "다른 사람의 묶음이다"),
		@ApiResponse(responseCode = "404", description = "없는 묶음이다")
	})
	@PutMapping("/{gearSetId}")
	public GearSetResponse update(
		@Parameter(hidden = true) @AuthenticationPrincipal MemberPrincipal principal,
		@Parameter(description = "묶음 ID", example = "3") @PathVariable Long gearSetId,
		@Valid @RequestBody SaveGearSetRequest request
	) {
		return gearApplicationService.update(gearSetId, SaveGearSetCommand.from(principal.getMemberId(), request));
	}

	@Operation(summary = "장비 묶음 지우기", description = "이미 올린 사진의 장비 표시는 남는다")
	@ApiResponses({
		@ApiResponse(responseCode = "200", description = "지웠다"),
		@ApiResponse(responseCode = "403", description = "다른 사람의 묶음이다"),
		@ApiResponse(responseCode = "404", description = "없는 묶음이다")
	})
	@DeleteMapping("/{gearSetId}")
	public ResponseEntity<Void> delete(
		@Parameter(hidden = true) @AuthenticationPrincipal MemberPrincipal principal,
		@Parameter(description = "묶음 ID", example = "3") @PathVariable Long gearSetId
	) {
		gearApplicationService.delete(principal.getMemberId(), gearSetId);
		return ResponseEntity.ok().build();
	}
}
