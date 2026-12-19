package xyz.ncookie.stargazer.domain.plan.dto.request;

import java.time.LocalDate;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Size;

@Schema(description = "계획 고치기. 보낸 것만 바뀐다. 장소를 바꾸려면 spotId 하나, 또는 latitude, longitude, name 셋을 보낸다")
public record UpdatePlanRequest(
	@Schema(description = "밤이 시작하는 날짜. 오늘 밤부터 7일 안", example = "2026-12-25")
	LocalDate date,

	Long spotId,

	@DecimalMin(value = "-90.0", message = "위도는 -90 이상이어야 합니다.")
	@DecimalMax(value = "90.0", message = "위도는 90 이하여야 합니다.")
	Double latitude,

	@DecimalMin(value = "-180.0", message = "경도는 -180 이상이어야 합니다.")
	@DecimalMax(value = "180.0", message = "경도는 180 이하여야 합니다.")
	Double longitude,

	@Size(max = 100, message = "이름은 100자까지 적을 수 있어요.")
	String name,

	@Schema(description = "새 출발지. 보내지 않으면 그대로 둔다")
	@Valid
	OriginRequest origin
) {
}
