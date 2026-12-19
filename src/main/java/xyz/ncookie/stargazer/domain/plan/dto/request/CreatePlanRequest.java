package xyz.ncookie.stargazer.domain.plan.dto.request;

import java.time.LocalDate;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

@Schema(description = "계획 만들기. 장소는 spotId 하나, 또는 latitude, longitude, name 셋으로 정한다")
public record CreatePlanRequest(
	@Schema(description = "밤이 시작하는 날짜. 오늘 밤부터 7일 안", example = "2026-12-24")
	@NotNull(message = "날짜를 보내 주세요.")
	LocalDate date,

	@Schema(description = "명소 ID", example = "1")
	Long spotId,

	@DecimalMin(value = "-90.0", message = "위도는 -90 이상이어야 합니다.")
	@DecimalMax(value = "90.0", message = "위도는 90 이하여야 합니다.")
	Double latitude,

	@DecimalMin(value = "-180.0", message = "경도는 -180 이상이어야 합니다.")
	@DecimalMax(value = "180.0", message = "경도는 180 이하여야 합니다.")
	Double longitude,

	@Schema(description = "좌표로 고른 곳의 이름. 100자까지", example = "안반데기 아래 공터")
	@Size(max = 100, message = "이름은 100자까지 적을 수 있어요.")
	String name,

	@Valid
	OriginRequest origin
) {
}
