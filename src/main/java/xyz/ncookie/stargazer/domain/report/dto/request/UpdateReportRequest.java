package xyz.ncookie.stargazer.domain.report.dto.request;

import java.util.List;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import xyz.ncookie.stargazer.domain.report.entity.ObservationReport;
import xyz.ncookie.stargazer.domain.report.entity.ReportCondition;
import xyz.ncookie.stargazer.domain.report.entity.ReportOutcome;

@Schema(description = "내 후기 고치기. 고른 것과 글은 통째로 바꾸고, 위치와 공개 여부는 보낸 것만 바꾼다")
public record UpdateReportRequest(

	@Schema(description = "그 밤이 어땠는지", example = "CLEAR", requiredMode = Schema.RequiredMode.REQUIRED)
	@NotNull
	ReportOutcome outcome,

	@Schema(description = "현장 사정. 빼거나 빈 배열이면 없음이다", example = "[\"STREETLIGHTS\"]")
	List<ReportCondition> conditions,

	@Schema(description = "글. 빼거나 비우면 글이 없어진다", example = "길가 공터에 차를 댔어요")
	@Size(max = ObservationReport.TEXT_MAX)
	String text,

	@Schema(description = "정확한 위치 공개 여부. 빼면 그대로 둔다. 좌표 후기만 보낼 수 있다", example = "true")
	Boolean locationPublic,

	@Schema(description = "옮길 자리의 위도. longitude와 함께 보낸다. 빼면 그대로 둔다. 좌표 후기만 보낼 수 있다",
		example = "37.6227")
	@DecimalMin(value = "-90.0", message = "위도는 -90.0 이상이어야 합니다.")
	@DecimalMax(value = "90.0", message = "위도는 90.0 이하이어야 합니다.")
	Double latitude,

	@Schema(description = "옮길 자리의 경도", example = "128.7392")
	@DecimalMin(value = "-180.0", message = "경도는 -180.0 이상이어야 합니다.")
	@DecimalMax(value = "180.0", message = "경도는 180.0 이하이어야 합니다.")
	Double longitude
) {

	@Schema(hidden = true)
	@AssertTrue(message = "위도와 경도는 함께 보내야 합니다.")
	public boolean isLocationPaired() {
		return (latitude == null) == (longitude == null);
	}
}
