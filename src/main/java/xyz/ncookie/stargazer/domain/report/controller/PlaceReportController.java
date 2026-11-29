package xyz.ncookie.stargazer.domain.report.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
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
import xyz.ncookie.stargazer.domain.report.application.dto.FindNearbyReportsCommand;
import xyz.ncookie.stargazer.domain.report.application.dto.PhotoSummaryCommand;
import xyz.ncookie.stargazer.domain.report.application.dto.SavePlaceReportCommand;
import xyz.ncookie.stargazer.domain.report.application.dto.UpdateReportCommand;
import xyz.ncookie.stargazer.domain.report.dto.request.CreatePlaceReportRequest;
import xyz.ncookie.stargazer.domain.report.dto.request.NearbyReportsRequest;
import xyz.ncookie.stargazer.domain.report.dto.request.RecentReportsRequest;
import xyz.ncookie.stargazer.domain.report.dto.request.UpdateReportRequest;
import xyz.ncookie.stargazer.domain.report.dto.response.NearbyReportsResponse;
import xyz.ncookie.stargazer.domain.report.dto.response.PhotoSummaryResponse;
import xyz.ncookie.stargazer.domain.report.dto.response.PlacedReportResponse;
import xyz.ncookie.stargazer.domain.report.dto.response.RecentReportsResponse;
import xyz.ncookie.stargazer.domain.report.dto.response.ReportMapResponse;
import xyz.ncookie.stargazer.global.security.principal.MemberPrincipal;

@Tag(name = "근처 후기", description = "좌표에 남기는 후기와, 어디를 보든 근처와 전국의 후기를 모아 본다")
@RestController
@RequestMapping("/api/v1/reports")
@RequiredArgsConstructor
public class PlaceReportController {

	private final ReportApplicationService reportApplicationService;

	@Operation(
		summary = "좌표에 후기 남기기",
		description = "명소가 아닌 자리에 후기를 남긴다. 같은 밤에 1km 안에 남긴 내 좌표 후기가 있으면 새로 만들지 않고 "
			+ "그 후기를 새 자리와 내용으로 고쳐 쓴다(reportId가 그대로다). 아직 오지 않은 밤은 안 된다. "
			+ "지역 이름은 저장할 때 찾고, 찾지 못하면 비워 둔 채 저장한다."
	)
	@ApiResponses({
		@ApiResponse(responseCode = "200", description = "저장한 후기. 내 후기라 정확한 좌표가 온다",
			content = @Content(schema = @Schema(implementation = PlacedReportResponse.class))),
		@ApiResponse(responseCode = "400", description = "좌표나 outcome이 없거나 잘못됐다. 한국 밖이다. 아직 오지 않은 밤이다"),
		@ApiResponse(responseCode = "401", description = "로그인하지 않았다"),
		@ApiResponse(responseCode = "429", description = "오늘 새로 남길 수 있는 좌표 후기 수를 넘었다")
	})
	@SecurityRequirement(name = "bearer-jwt")
	@PostMapping
	public PlacedReportResponse create(
		@Parameter(hidden = true) @AuthenticationPrincipal MemberPrincipal principal,
		@Valid @RequestBody CreatePlaceReportRequest request
	) {
		return reportApplicationService.saveAt(SavePlaceReportCommand.from(principal.getMemberId(), request));
	}

	@Operation(
		summary = "근처 후기",
		description = "spotId나 lat, lon을 중심으로 반경 안의 후기를 늦은 밤부터 준다. spotId로 물으면 그 명소의 후기는 "
			+ "here에 따로 오고 nearby에서는 빠진다. 위치를 공개하지 않은 좌표 후기는 약 2km 칸의 가운데를 자리로 삼아 "
			+ "반경과 거리를 재고, 좌표는 싣지 않는다. 로그인하지 않아도 볼 수 있다."
	)
	@ApiResponses({
		@ApiResponse(responseCode = "200", description = "근처 후기",
			content = @Content(schema = @Schema(implementation = NearbyReportsResponse.class))),
		@ApiResponse(responseCode = "400", description = "중심이 없거나 반경, 쪽 번호가 범위 밖이다"),
		@ApiResponse(responseCode = "404", description = "없는 명소다")
	})
	@GetMapping("/nearby")
	public NearbyReportsResponse nearby(
		@Parameter(hidden = true) @AuthenticationPrincipal MemberPrincipal principal,
		@Valid @ModelAttribute NearbyReportsRequest request
	) {
		return reportApplicationService.getNearby(FindNearbyReportsCommand.from(memberIdOf(principal), request));
	}

	@Operation(summary = "전국 최근 후기", description = "모든 후기를 최근에 올라온 것부터 한 쪽에 20개씩 준다. 로그인하지 않아도 볼 수 있다.")
	@ApiResponses({
		@ApiResponse(responseCode = "200", description = "최근 후기",
			content = @Content(schema = @Schema(implementation = RecentReportsResponse.class))),
		@ApiResponse(responseCode = "400", description = "쪽 번호가 0보다 작다")
	})
	@GetMapping("/recent")
	public RecentReportsResponse recent(
		@Parameter(hidden = true) @AuthenticationPrincipal MemberPrincipal principal,
		@Valid @ModelAttribute RecentReportsRequest request
	) {
		return reportApplicationService.getRecent(request.page() != null ? request.page() : 0, memberIdOf(principal));
	}

	@Operation(
		summary = "지도의 후기 레이어",
		description = "후기가 있는 자리와 수. 명소 후기는 명소마다, 위치를 공개한 좌표 후기는 좌표마다 points에 오고, "
			+ "위치를 공개하지 않은 좌표 후기는 지역마다 areas에 온다. 로그인하지 않아도 볼 수 있다."
	)
	@ApiResponses({
		@ApiResponse(responseCode = "200", description = "후기 레이어",
			content = @Content(schema = @Schema(implementation = ReportMapResponse.class)))
	})
	@GetMapping("/map")
	public ReportMapResponse map() {
		return reportApplicationService.getMap();
	}

	@Operation(
		summary = "명소별 최근 사진",
		description = "여러 명소의 최근 사진을 한 번에 받는다. 명소 후기에 붙은 사진 중 남에게 보이는 것(올리기가 끝났고 "
			+ "가려지지 않은 사진, 영상 제외)만이다. latest는 다녀온 밤이 늦은 것부터 최대 5개, 같은 밤이면 나중에 올린 것이 "
			+ "먼저다. 사진이 없는 명소와 없는 명소 번호는 spots에서 빠진다. 로그인하지 않아도 볼 수 있다."
	)
	@ApiResponses({
		@ApiResponse(responseCode = "200", description = "명소별 사진",
			content = @Content(schema = @Schema(implementation = PhotoSummaryResponse.class))),
		@ApiResponse(responseCode = "400", description = "spotIds가 없거나 비었다. 숫자가 아닌 값이 있다. 중복을 뺀 수가 50개를 넘는다")
	})
	@GetMapping("/photos/summary")
	public PhotoSummaryResponse photoSummary(
		@Parameter(description = "명소 ID를 쉼표로 구분, 1~50개", example = "1,2,3") @RequestParam String spotIds
	) {
		return reportApplicationService.getPhotoSummary(PhotoSummaryCommand.from(spotIds));
	}

	@Operation(summary = "후기 하나", description = "내 후기면 정확한 좌표와 글, 가려진 사진까지 온다. 로그인하지 않아도 볼 수 있다.")
	@ApiResponses({
		@ApiResponse(responseCode = "200", description = "후기",
			content = @Content(schema = @Schema(implementation = PlacedReportResponse.class))),
		@ApiResponse(responseCode = "404", description = "없는 후기다")
	})
	@GetMapping("/{reportId}")
	public PlacedReportResponse get(
		@Parameter(hidden = true) @AuthenticationPrincipal MemberPrincipal principal,
		@Parameter(description = "후기 ID", example = "12") @PathVariable Long reportId
	) {
		return reportApplicationService.getOne(reportId, memberIdOf(principal));
	}

	@Operation(
		summary = "내 후기 고치기",
		description = "고른 것과 글은 통째로 바꾼다. locationPublic, latitude, longitude는 보낸 것만 바꾸고 좌표 후기만 "
			+ "보낼 수 있다. 자리를 옮기면 지역 이름을 새로 찾는다. 명소 후기도 고른 것과 글은 이걸로 고칠 수 있다."
	)
	@ApiResponses({
		@ApiResponse(responseCode = "200", description = "고친 후기",
			content = @Content(schema = @Schema(implementation = PlacedReportResponse.class))),
		@ApiResponse(responseCode = "400", description = "값이 잘못됐거나, 한국 밖으로 옮기거나, 명소 후기에 위치나 공개 여부를 보냈다"),
		@ApiResponse(responseCode = "401", description = "로그인하지 않았다"),
		@ApiResponse(responseCode = "403", description = "다른 사람의 후기다"),
		@ApiResponse(responseCode = "404", description = "없는 후기다")
	})
	@SecurityRequirement(name = "bearer-jwt")
	@PutMapping("/{reportId}")
	public PlacedReportResponse update(
		@Parameter(hidden = true) @AuthenticationPrincipal MemberPrincipal principal,
		@Parameter(description = "후기 ID", example = "12") @PathVariable Long reportId,
		@Valid @RequestBody UpdateReportRequest request
	) {
		return reportApplicationService.update(UpdateReportCommand.from(principal.getMemberId(), reportId, request));
	}

	@Operation(summary = "내 후기 지우기", description = "후기와 붙은 사진을 함께 지운다. 명소 후기도 된다.")
	@ApiResponses({
		@ApiResponse(responseCode = "200", description = "지웠다"),
		@ApiResponse(responseCode = "401", description = "로그인하지 않았다"),
		@ApiResponse(responseCode = "403", description = "다른 사람의 후기다"),
		@ApiResponse(responseCode = "404", description = "없는 후기다")
	})
	@SecurityRequirement(name = "bearer-jwt")
	@DeleteMapping("/{reportId}")
	public ResponseEntity<Void> delete(
		@Parameter(hidden = true) @AuthenticationPrincipal MemberPrincipal principal,
		@Parameter(description = "후기 ID", example = "12") @PathVariable Long reportId
	) {
		reportApplicationService.delete(principal.getMemberId(), reportId);
		return ResponseEntity.ok().build();
	}

	private static Long memberIdOf(MemberPrincipal principal) {
		return principal != null ? principal.getMemberId() : null;
	}
}
