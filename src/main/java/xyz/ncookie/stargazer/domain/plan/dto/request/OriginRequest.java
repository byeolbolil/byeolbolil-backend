package xyz.ncookie.stargazer.domain.plan.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import xyz.ncookie.stargazer.domain.plan.model.PlanOrigin;

@Schema(description = "이동 시간을 셈하는 출발지")
public record OriginRequest(
	@NotNull(message = "출발지의 위도를 보내 주세요.")
	@DecimalMin(value = "-90.0", message = "위도는 -90 이상이어야 합니다.")
	@DecimalMax(value = "90.0", message = "위도는 90 이하여야 합니다.")
	Double latitude,

	@NotNull(message = "출발지의 경도를 보내 주세요.")
	@DecimalMin(value = "-180.0", message = "경도는 -180 이상이어야 합니다.")
	@DecimalMax(value = "180.0", message = "경도는 180 이하여야 합니다.")
	Double longitude,

	@Schema(description = "출발지 이름. 100자까지", example = "서울 강남역")
	@Size(max = 100, message = "출발지 이름은 100자까지 적을 수 있어요.")
	String name
) {

	public PlanOrigin toOrigin() {
		return new PlanOrigin(latitude, longitude, name == null || name.isBlank() ? null : name.strip());
	}
}
