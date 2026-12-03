package xyz.ncookie.stargazer.domain.report.dto.response;

import java.util.List;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "명소별 최근 사진. 사진이 하나도 없는 명소는 들어 있지 않다")
public record PhotoSummaryResponse(

	@Schema(description = "보낸 spotIds의 순서. 사진이 있는 명소만")
	List<SpotPhotos> spots
) {

	@Schema(description = "한 명소의 사진")
	public record SpotPhotos(

		@Schema(description = "명소 ID", example = "1")
		Long spotId,

		@Schema(description = "남에게 보이는 사진 수. 명소 바로 옆의 좌표 후기 사진도 센다. 영상과 가려진 사진, 올리는 중인 것은 세지 않는다", example = "12")
		long photoCount,

		@Schema(description = "다녀온 밤이 늦은 것부터 최대 5개. 같은 밤이면 나중에 올린 것이 먼저")
		List<Photo> latest
	) {
	}

	@Schema(description = "사진 하나")
	public record Photo(

		@Schema(description = "사진 ID", example = "31")
		Long mediaId,

		@Schema(description = "붙은 후기 ID", example = "14")
		Long reportId,

		@Schema(description = "본 파일 주소", example = "https://img.byeolbolil.com/reports/14/0f6c.jpg")
		String url,

		@Schema(description = "목록용 작은 사진 주소", example = "https://img.byeolbolil.com/reports/14/0f6c-s.jpg")
		String thumbUrl,

		@Schema(description = "가로 픽셀", example = "2048")
		int width,

		@Schema(description = "세로 픽셀", example = "1365")
		int height,

		@Schema(description = "올린 사람의 닉네임", example = "별지기")
		String nickname,

		@Schema(description = "다녀온 밤(yyyy-MM-dd)", example = "2026-11-27")
		String nightDate
	) {
	}
}
