package xyz.ncookie.stargazer.domain.report.dto.response;

import java.util.List;

import io.swagger.v3.oas.annotations.media.Schema;
import xyz.ncookie.stargazer.domain.media.dto.response.MediaResponse;
import xyz.ncookie.stargazer.domain.report.entity.MoonStage;
import xyz.ncookie.stargazer.domain.report.entity.ReportCondition;
import xyz.ncookie.stargazer.domain.report.entity.ReportOutcome;

@Schema(description = "어디에 남긴 것인지가 함께 있는 관측 후기 하나")
public record PlacedReportResponse(

	@Schema(description = "후기 ID", example = "12")
	Long reportId,

	@Schema(description = "다녀온 밤이 시작한 날짜", example = "2026-11-28")
	String nightDate,

	@Schema(description = "처음 남긴 시각(UTC)", example = "2026-11-28T14:05:00Z")
	String createdAt,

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

	@Schema(description = "글. 남의 후기는 보이는 사진이 있고 가려진 사진이 없을 때만 온다. 내 후기에는 늘 온다")
	String text,

	@Schema(description = "붙은 사진과 영상. 남의 후기는 보이는 것만, 내 후기는 가려진 것도 온다")
	List<MediaResponse> media,

	@Schema(description = "명소 후기면 명소 ID. 좌표 후기는 null", example = "1")
	Long spotId,

	@Schema(description = "명소 후기면 명소 이름. 좌표 후기는 null", example = "강릉 안반데기")
	String spotTitle,

	@Schema(description = "좌표 후기가 어디쯤인지. 찾지 못했거나 명소 후기면 null", example = "강릉시 왕산면")
	String areaName,

	@Schema(description = "남에게 정확한 자리가 보이는지. 명소 후기는 늘 true, 좌표 후기는 남긴 사람이 고른 값", example = "false")
	boolean locationPublic,

	@Schema(description = "자리의 위도. locationPublic이 false인 남의 후기는 null이다", example = "37.62633")
	Double latitude,

	@Schema(description = "자리의 경도. latitude와 같은 때에 null이다", example = "128.73942")
	Double longitude,

	@Schema(description = "중심에서 대략의 거리(km). 1km 단위로 올린 값이고 근처 후기에만 온다", example = "3")
	Integer distanceKm,

	@Schema(description = "내가 남긴 후기인지", example = "false")
	boolean mine
) {
}
