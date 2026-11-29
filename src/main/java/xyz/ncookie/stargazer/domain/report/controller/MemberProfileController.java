package xyz.ncookie.stargazer.domain.report.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import xyz.ncookie.stargazer.domain.report.application.ReportApplicationService;
import xyz.ncookie.stargazer.domain.report.dto.response.MemberProfileResponse;

@Tag(name = "프로필", description = "닉네임을 누르면 보이는 그 사람의 달과 후기")
@RestController
@RequestMapping("/api/v1/members/{memberId}/profile")
@RequiredArgsConstructor
public class MemberProfileController {

	private final ReportApplicationService reportApplicationService;

	@Operation(
		summary = "회원의 프로필",
		description = "달 단계, 다녀온 밤의 수, 사진의 수와 그 사람의 후기 한 쪽. 로그인하지 않아도 볼 수 있다. "
			+ "순위나 점수는 없다. 쪽 크기는 기본 20이고 50까지다."
	)
	@ApiResponses({
		@ApiResponse(responseCode = "200", description = "프로필",
			content = @Content(schema = @Schema(implementation = MemberProfileResponse.class))),
		@ApiResponse(responseCode = "404", description = "없거나 탈퇴한 회원이다")
	})
	@GetMapping
	public MemberProfileResponse profile(
		@Parameter(description = "회원 번호", example = "7") @PathVariable Long memberId,
		@Parameter(description = "후기의 쪽 번호. 0부터", example = "0") @RequestParam(defaultValue = "0") int page,
		@Parameter(description = "한 쪽의 후기 수. 1~50", example = "20") @RequestParam(defaultValue = "20") int size
	) {
		return reportApplicationService.getProfile(memberId, page, size);
	}
}
