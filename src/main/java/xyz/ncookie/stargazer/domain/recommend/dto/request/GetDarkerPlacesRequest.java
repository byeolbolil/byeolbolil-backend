package xyz.ncookie.stargazer.domain.recommend.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

@Schema(description = "한 좌표보다 어두운 가까운 곳 요청")
public record GetDarkerPlacesRequest(

	@Schema(description = "기준 위도", example = "37.5326")
	@NotNull(message = "위도를 보내야 합니다.")
	@DecimalMin(value = "-90.0", message = "위도는 -90.0 이상이어야 합니다.")
	@DecimalMax(value = "90.0", message = "위도는 90.0 이하이어야 합니다.")
	Double lat,

	@Schema(description = "기준 경도", example = "127.0246")
	@NotNull(message = "경도를 보내야 합니다.")
	@DecimalMin(value = "-180.0", message = "경도는 -180.0 이상이어야 합니다.")
	@DecimalMax(value = "180.0", message = "경도는 180.0 이하이어야 합니다.")
	Double lon,

	@Schema(description = "찾는 범위(km, 직선거리). 10~200, 빠지면 100", example = "100")
	@Min(value = 10, message = "찾는 범위는 10km 이상이어야 합니다.")
	@Max(value = 200, message = "찾는 범위는 200km 이하이어야 합니다.")
	Integer radiusKm
) {
}
