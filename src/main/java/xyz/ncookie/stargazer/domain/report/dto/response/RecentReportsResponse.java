package xyz.ncookie.stargazer.domain.report.dto.response;

import java.util.List;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "전국의 관측 후기. 최근에 올라온 것부터")
public record RecentReportsResponse(

	@Schema(description = "쪽 번호", example = "0")
	int page,

	@Schema(description = "다음 쪽이 있는지", example = "true")
	boolean hasNext,

	@Schema(description = "후기. 처음 남긴 시각이 늦은 것부터 한 쪽에 20개. distanceKm는 null이다")
	List<PlacedReportResponse> reports
) {
}
