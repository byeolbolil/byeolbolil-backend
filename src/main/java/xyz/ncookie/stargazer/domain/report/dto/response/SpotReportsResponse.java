package xyz.ncookie.stargazer.domain.report.dto.response;

import java.util.List;
import java.util.Map;

import io.swagger.v3.oas.annotations.media.Schema;
import xyz.ncookie.stargazer.domain.report.entity.ReportOutcome;

@Schema(description = "한 명소의 관측 후기")
public record SpotReportsResponse(

	@Schema(description = "명소 ID", example = "1")
	Long spotId,

	@Schema(description = "이 명소에 남은 후기의 수. 명소 바로 옆(300m 안)에 위치를 공개해 남긴 좌표 후기도 센다", example = "3")
	long total,

	@Schema(description = "고른 것별 후기 수. 네 값이 모두 들어 있다",
		example = "{\"CLEAR\": 2, \"PARTLY\": 0, \"CLOUDED\": 1, \"NO_ACCESS\": 0}")
	Map<ReportOutcome, Long> counts,

	@Schema(description = "최근 후기. 늦은 밤부터 20개까지. 명소 바로 옆의 좌표 후기는 spotId가 null이다")
	List<ReportResponse> recent,

	@Schema(description = "이 명소에 내가 남긴 명소 후기. 늦은 밤부터. 바로 옆의 좌표 후기는 들지 않는다. 로그인하지 않았으면 빈 배열")
	List<ReportResponse> mine
) {
}
