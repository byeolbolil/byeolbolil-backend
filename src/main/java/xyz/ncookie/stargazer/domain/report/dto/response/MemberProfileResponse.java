package xyz.ncookie.stargazer.domain.report.dto.response;

import java.util.List;

import io.swagger.v3.oas.annotations.media.Schema;
import xyz.ncookie.stargazer.domain.report.entity.MoonStage;

@Schema(description = "회원의 공개 프로필과 그 사람의 후기 한 쪽")
public record MemberProfileResponse(

	@Schema(description = "회원 번호", example = "7")
	Long memberId,

	@Schema(description = "지금 닉네임", example = "별지기")
	String nickname,

	@Schema(description = "달 단계", example = "HALF")
	MoonStage moon,

	@Schema(description = "다녀온 밤의 수. 같은 밤에 여러 곳을 남겨도 한 밤이다", example = "8")
	long nights,

	@Schema(description = "남에게 보이는 사진의 수. 가려진 것과 올리는 중인 것, 영상은 세지 않는다", example = "12")
	long photos,

	@Schema(description = "이 쪽의 번호. 0부터", example = "0")
	int page,

	@Schema(description = "한 쪽에 담는 후기의 수", example = "20")
	int size,

	@Schema(description = "다음 쪽이 있는지", example = "false")
	boolean hasNext,

	@Schema(description = "후기. 늦은 밤부터, 같은 밤이면 나중에 고친 것부터. 남에게 보이는 모습이다")
	List<ReportResponse> reports
) {
}
