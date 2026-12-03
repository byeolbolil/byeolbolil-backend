package xyz.ncookie.stargazer.domain.report.dto.response;

import java.util.List;

import io.swagger.v3.oas.annotations.media.Schema;
import xyz.ncookie.stargazer.domain.report.domain.ReportDomainService.HiddenArea;
import xyz.ncookie.stargazer.domain.report.domain.ReportDomainService.ReportMap;
import xyz.ncookie.stargazer.domain.report.domain.ReportDomainService.ShownPoint;

@Schema(description = "지도의 후기 레이어. 자리가 보이는 후기는 자리마다, 위치를 공개하지 않은 후기는 지역마다 센다")
public record ReportMapResponse(

	@Schema(description = "명소 후기(명소마다)와 위치를 공개한 좌표 후기(좌표마다). 명소 바로 옆의 좌표 후기는 그 명소의 항목에 센다")
	List<Point> points,

	@Schema(description = "위치를 공개하지 않은 좌표 후기. 지역 이름마다 묶고, 이름을 모르면 약 2km 칸마다 묶는다")
	List<Area> areas
) {

	public static ReportMapResponse from(ReportMap map) {
		return new ReportMapResponse(
			map.points().stream().map(Point::from).toList(),
			map.areas().stream().map(Area::from).toList());
	}

	@Schema(description = "후기가 있는 자리 하나")
	public record Point(

		@Schema(description = "명소 ID. 좌표 후기면 null", example = "1")
		Long spotId,

		@Schema(description = "명소 이름. 좌표 후기면 null", example = "강릉 안반데기")
		String spotTitle,

		@Schema(description = "위도", example = "37.62633")
		double latitude,

		@Schema(description = "경도", example = "128.73942")
		double longitude,

		@Schema(description = "이 자리의 후기 수", example = "4")
		long count
	) {

		static Point from(ShownPoint point) {
			return new Point(point.spotId(), point.spotTitle(), point.latitude(), point.longitude(), point.count());
		}
	}

	@Schema(description = "위치를 공개하지 않은 후기의 지역 하나")
	public record Area(

		@Schema(description = "지역 이름. 모르면 null", example = "강릉시 왕산면")
		String areaName,

		@Schema(description = "표식을 둘 위도. 후기 자리가 든 칸 가운데들의 평균이다", example = "37.63")
		double latitude,

		@Schema(description = "표식을 둘 경도", example = "128.73")
		double longitude,

		@Schema(description = "이 지역의 후기 수", example = "2")
		long count
	) {

		static Area from(HiddenArea area) {
			return new Area(area.areaName(), area.latitude(), area.longitude(), area.count());
		}
	}
}
