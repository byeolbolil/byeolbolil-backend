package xyz.ncookie.stargazer.domain.media.dto.response;

import java.util.Map;

import io.swagger.v3.oas.annotations.media.Schema;
import xyz.ncookie.stargazer.domain.media.entity.FlagReason;

@Schema(description = "신고가 쌓여 가려진 사진이나 영상. 관리자가 되살리거나 지운다")
public record HiddenMediaResponse(

	@Schema(description = "사진이나 영상과 그 주소")
	MediaResponse media,

	@Schema(description = "붙은 후기 ID", example = "12")
	Long reportId,

	@Schema(description = "명소 ID. 좌표 후기면 null", example = "1")
	Long spotId,

	@Schema(description = "명소 이름. 좌표 후기면 null", example = "안반데기")
	String spotName,

	@Schema(description = "좌표 후기의 지역 이름. 명소 후기이거나 찾지 못했으면 null", example = "강릉시 왕산면")
	String areaName,

	@Schema(description = "다녀온 밤", example = "2026-11-27")
	String nightDate,

	@Schema(description = "올린 회원 ID", example = "7")
	Long memberId,

	@Schema(description = "올린 사람의 지금 닉네임", example = "별지기")
	String nickname,

	@Schema(description = "후기의 글. 없으면 null")
	String text,

	@Schema(description = "사유별 신고 수", example = "{\"AD\": 3}")
	Map<FlagReason, Long> flags
) {
}
