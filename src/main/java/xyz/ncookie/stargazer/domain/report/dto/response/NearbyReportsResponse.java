package xyz.ncookie.stargazer.domain.report.dto.response;

import java.util.List;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "한 자리 근처의 관측 후기. 명소를 중심으로 물으면 그 명소의 후기와 다른 자리의 후기를 나눈다")
public record NearbyReportsResponse(

	@Schema(description = "중심의 위도. spotId로 물으면 명소 좌표다", example = "37.62633")
	double latitude,

	@Schema(description = "중심의 경도", example = "128.73942")
	double longitude,

	@Schema(description = "반경(km)", example = "5")
	int radiusKm,

	@Schema(description = "중심으로 삼은 명소 ID. lat, lon으로 물었으면 null", example = "1")
	Long spotId,

	@Schema(description = "중심 명소의 후기와 그 명소 바로 옆의 좌표 후기. 늦은 밤부터 20개까지. 쪽과 상관없이 같고, lat, lon으로 물었으면 빈 배열")
	List<PlacedReportResponse> here,

	@Schema(description = "반경 안의 다른 후기. here에 든 후기는 빠진다. 늦은 밤부터 한 쪽에 20개")
	List<PlacedReportResponse> nearby,

	@Schema(description = "nearby의 쪽 번호", example = "0")
	int page,

	@Schema(description = "nearby의 다음 쪽이 있는지", example = "false")
	boolean hasNext
) {
}
