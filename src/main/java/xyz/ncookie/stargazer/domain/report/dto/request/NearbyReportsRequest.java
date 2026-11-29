package xyz.ncookie.stargazer.domain.report.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import xyz.ncookie.stargazer.domain.report.domain.ReportDomainService;

@Schema(description = "근처 후기 조회. spotId나 lat, lon 가운데 하나로 중심을 정한다")
public record NearbyReportsRequest(

	@Schema(description = "중심으로 삼을 명소 ID. 주면 lat, lon은 쓰지 않고, 그 명소의 후기를 따로 나눠 준다", example = "1")
	Long spotId,

	@Schema(description = "중심의 위도", example = "37.62")
	@DecimalMin(value = "-90.0", message = "위도는 -90.0 이상이어야 합니다.")
	@DecimalMax(value = "90.0", message = "위도는 90.0 이하이어야 합니다.")
	Double lat,

	@Schema(description = "중심의 경도", example = "128.74")
	@DecimalMin(value = "-180.0", message = "경도는 -180.0 이상이어야 합니다.")
	@DecimalMax(value = "180.0", message = "경도는 180.0 이하이어야 합니다.")
	Double lon,

	@Schema(description = "반경(km). 빼면 5, 1부터 30까지", example = "5")
	@Min(value = 1, message = "반경은 1km 이상이어야 합니다.")
	@Max(value = ReportDomainService.MAX_RADIUS_KM, message = "반경은 30km 이하이어야 합니다.")
	Integer radiusKm,

	@Schema(description = "근처 후기의 쪽 번호. 0부터, 빼면 0", example = "0")
	@Min(value = 0, message = "쪽 번호는 0 이상이어야 합니다.")
	Integer page
) {
}
