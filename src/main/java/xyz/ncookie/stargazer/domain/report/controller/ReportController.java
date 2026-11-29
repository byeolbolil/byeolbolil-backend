package xyz.ncookie.stargazer.domain.report.controller;

import java.time.LocalDate;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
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
import xyz.ncookie.stargazer.domain.report.application.ReportApplicationService;
import xyz.ncookie.stargazer.domain.report.application.dto.SaveReportCommand;
import xyz.ncookie.stargazer.domain.report.dto.request.SaveReportRequest;
import xyz.ncookie.stargazer.domain.report.dto.response.ReportResponse;
import xyz.ncookie.stargazer.domain.report.dto.response.SpotReportsResponse;
import xyz.ncookie.stargazer.global.security.principal.MemberPrincipal;

@Tag(name = "관측 후기", description = "명소에 다녀온 밤이 어땠는지 고르는 것만으로 남기고 본다")
@RestController
@RequestMapping("/api/v1/spots/{spotId}/reports")
@RequiredArgsConstructor
public class ReportController {

	private final ReportApplicationService reportApplicationService;

	@Operation(
		summary = "후기 남기기",
		description = "그 밤의 후기를 남긴다. 같은 밤에 이미 남겼으면 고쳐 쓰고 reportId는 그대로다. "
			+ "열린 관측지에 남길 수 있고, 아직 오지 않은 밤은 안 된다. 새벽 4시 전에는 지난 저녁에 시작한 밤이 오늘 밤이다."
	)
	@ApiResponses({
		@ApiResponse(responseCode = "200", description = "저장한 후기",
			content = @Content(schema = @Schema(implementation = ReportResponse.class))),
		@ApiResponse(responseCode = "400", description = "outcome이 없거나 없는 값이다. 아직 오지 않은 밤이다. 체험 시설이나 뺀 명소다"),
		@ApiResponse(responseCode = "401", description = "로그인하지 않았다"),
		@ApiResponse(responseCode = "404", description = "없는 명소다")
	})
	@SecurityRequirement(name = "bearer-jwt")
	@PutMapping("/{nightDate}")
	public ReportResponse save(
		@Parameter(hidden = true) @AuthenticationPrincipal MemberPrincipal principal,
		@Parameter(description = "명소 ID", example = "1") @PathVariable Long spotId,
		@Parameter(description = "다녀온 밤이 시작한 날짜", example = "2026-11-28")
		@PathVariable @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate nightDate,
		@Valid @RequestBody SaveReportRequest request
	) {
		return reportApplicationService.save(
			SaveReportCommand.from(principal.getMemberId(), spotId, nightDate, request));
	}

	@Operation(summary = "내 후기 지우기", description = "그 밤에 내가 남긴 후기를 지운다. 남의 후기는 지울 수 없다.")
	@ApiResponses({
		@ApiResponse(responseCode = "200", description = "지웠다"),
		@ApiResponse(responseCode = "401", description = "로그인하지 않았다"),
		@ApiResponse(responseCode = "404", description = "없는 명소이거나 그 밤에 내가 남긴 후기가 없다")
	})
	@SecurityRequirement(name = "bearer-jwt")
	@DeleteMapping("/{nightDate}")
	public ResponseEntity<Void> delete(
		@Parameter(hidden = true) @AuthenticationPrincipal MemberPrincipal principal,
		@Parameter(description = "명소 ID", example = "1") @PathVariable Long spotId,
		@Parameter(description = "다녀온 밤이 시작한 날짜", example = "2026-11-28")
		@PathVariable @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate nightDate
	) {
		reportApplicationService.delete(principal.getMemberId(), spotId, nightDate);
		return ResponseEntity.ok().build();
	}

	@Operation(
		summary = "명소의 후기",
		description = "최근 후기와 고른 것별 개수. 로그인하지 않아도 볼 수 있고, 로그인하면 내가 남긴 후기가 함께 온다."
	)
	@ApiResponses({
		@ApiResponse(responseCode = "200", description = "후기",
			content = @Content(schema = @Schema(implementation = SpotReportsResponse.class))),
		@ApiResponse(responseCode = "400", description = "체험 시설이나 뺀 명소다"),
		@ApiResponse(responseCode = "404", description = "없는 명소다")
	})
	@GetMapping
	public SpotReportsResponse list(
		@Parameter(hidden = true) @AuthenticationPrincipal MemberPrincipal principal,
		@Parameter(description = "명소 ID", example = "1") @PathVariable Long spotId
	) {
		return reportApplicationService.getReports(spotId, principal != null ? principal.getMemberId() : null);
	}
}
