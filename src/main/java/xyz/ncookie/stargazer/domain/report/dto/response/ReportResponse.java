package xyz.ncookie.stargazer.domain.report.dto.response;

import java.util.List;

import io.swagger.v3.oas.annotations.media.Schema;
import xyz.ncookie.stargazer.domain.media.dto.response.MediaResponse;
import xyz.ncookie.stargazer.domain.report.entity.ObservationReport;
import xyz.ncookie.stargazer.domain.report.entity.MoonStage;
import xyz.ncookie.stargazer.domain.report.entity.ReportCondition;
import xyz.ncookie.stargazer.domain.report.entity.ReportOutcome;

@Schema(description = "관측 후기 하나")
public record ReportResponse(

	@Schema(description = "후기 ID. 같은 밤에 고쳐 써도 바뀌지 않는다", example = "12")
	Long reportId,

	@Schema(description = "다녀온 밤이 시작한 날짜", example = "2026-11-28")
	String nightDate,

	@Schema(description = "처음 남긴 시각(UTC). 고쳐 써도 바뀌지 않는다", example = "2026-11-28T14:05:00Z")
	String createdAt,

	@Schema(description = "명소 ID. 좌표 후기(프로필, 명소 바로 옆의 좌표 후기)는 null", example = "1")
	Long spotId,

	@Schema(description = "명소 이름. 좌표 후기는 null", example = "강릉 안반데기")
	String spotName,

	@Schema(description = "남긴 사람의 회원 번호. 프로필을 여는 데 쓴다", example = "7")
	Long memberId,

	@Schema(description = "남긴 사람의 지금 닉네임", example = "별지기")
	String nickname,

	@Schema(description = "남긴 사람의 달 단계. 다녀온 밤의 수로 정해진다", example = "HALF")
	MoonStage moon,

	@Schema(description = "그 밤이 어땠는지", example = "CLEAR")
	ReportOutcome outcome,

	@Schema(description = "현장 사정. 없으면 빈 배열", example = "[\"STREETLIGHTS\"]")
	List<ReportCondition> conditions,

	@Schema(description = "사진과 함께 적은 글. 없거나, 보이는 사진이 없거나, 가려진 사진이 있으면 null. "
		+ "내 후기(mine)에는 늘 온다", example = "주차장 왼쪽 끝이 가장 어두웠어요")
	String text,

	@Schema(description = "붙은 사진과 영상. 올린 순서대로. 최근 후기(recent)에는 보이는 것만, 내 후기(mine)에는 가려진 것도 온다")
	List<MediaResponse> media
) {

	public static ReportResponse from(ObservationReport report, MoonStage moon, String text,
		List<MediaResponse> media) {
		return new ReportResponse(
			report.getId(),
			report.getNightDate().toString(),
			report.getCreatedAt().toString(),
			report.getSpot() != null ? report.getSpot().getId() : null,
			report.getSpot() != null ? report.getSpot().getTitle() : null,
			report.getMember().getId(),
			report.getMember().getNickname(),
			moon,
			report.getOutcome(),
			List.copyOf(report.getConditions()),
			text,
			media);
	}
}
