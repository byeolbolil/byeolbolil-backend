package xyz.ncookie.stargazer.domain.member.dto.response;

import com.fasterxml.jackson.annotation.JsonInclude;

import io.swagger.v3.oas.annotations.media.Schema;
import xyz.ncookie.stargazer.domain.member.entity.AuthProvider;
import xyz.ncookie.stargazer.domain.member.entity.Member;

@Schema(description = "회원 정보 응답 DTO")
public record MemberInfoResponse(
	@Schema(description = "회원 ID", example = "1")
	Long memberId,
	
	@Schema(description = "닉네임", example = "별보러가자")
	String nickname,

	@Schema(description = "가입 방식. LOCAL이면 비밀번호로, 나머지는 제공자 로그인을 거쳐 탈퇴한다", example = "KAKAO")
	AuthProvider authProvider,

	@Schema(description = "가입한 이메일. 본인의 정보에만 있고, 제공자가 이메일을 주지 않은 소셜 회원이면 없다", example = "star@example.com")
	@JsonInclude(JsonInclude.Include.NON_NULL)
	String email
) {

	public static MemberInfoResponse from(Member member) {

		return new MemberInfoResponse(member.getId(), member.getNickname(), member.getAuthProvider(), member.getEmail());
	}

	/** 본인이 아닌 사람(관리자)에게 주는 모양. 이메일을 싣지 않는다 */
	public static MemberInfoResponse withoutEmail(Member member) {

		return new MemberInfoResponse(member.getId(), member.getNickname(), member.getAuthProvider(), null);
	}
}
