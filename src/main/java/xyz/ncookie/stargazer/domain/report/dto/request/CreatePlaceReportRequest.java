package xyz.ncookie.stargazer.domain.report.dto.request;

import java.time.LocalDate;
import java.util.List;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import xyz.ncookie.stargazer.domain.report.entity.ObservationReport;
import xyz.ncookie.stargazer.domain.report.entity.ReportCondition;
import xyz.ncookie.stargazer.domain.report.entity.ReportOutcome;

@Schema(description = "명소가 아닌 자리에 남기는 관측 후기")
public record CreatePlaceReportRequest(

	@Schema(description = "후기를 남길 자리의 위도", example = "37.6227", requiredMode = Schema.RequiredMode.REQUIRED)
	@NotNull(message = "위도를 보내야 합니다.")
	@DecimalMin(value = "-90.0", message = "위도는 -90.0 이상이어야 합니다.")
	@DecimalMax(value = "90.0", message = "위도는 90.0 이하이어야 합니다.")
	Double latitude,

	@Schema(description = "후기를 남길 자리의 경도", example = "128.7392", requiredMode = Schema.RequiredMode.REQUIRED)
	@NotNull(message = "경도를 보내야 합니다.")
	@DecimalMin(value = "-180.0", message = "경도는 -180.0 이상이어야 합니다.")
	@DecimalMax(value = "180.0", message = "경도는 180.0 이하이어야 합니다.")
	Double longitude,

	@Schema(description = "다녀온 밤이 시작한 날짜. 아직 오지 않은 밤은 안 된다", example = "2026-11-28",
		requiredMode = Schema.RequiredMode.REQUIRED)
	@NotNull(message = "다녀온 밤을 보내야 합니다.")
	LocalDate nightDate,

	@Schema(description = "그 밤이 어땠는지. 명소 후기와 같다", example = "CLEAR", requiredMode = Schema.RequiredMode.REQUIRED)
	@NotNull
	ReportOutcome outcome,

	@Schema(description = "현장 사정. 명소 후기와 같다", example = "[\"STREETLIGHTS\"]")
	List<ReportCondition> conditions,

	@Schema(description = "사진을 붙일 때 함께 적는 글. 2000자까지", example = "길가 공터에 차를 댔어요")
	@Size(max = ObservationReport.TEXT_MAX)
	String text,

	@Schema(description = "정확한 위치를 남에게 보여 줄지. 빼면 false다. false면 남에게는 지역 이름과 대략의 거리만 보인다",
		example = "false")
	Boolean locationPublic
) {
}
