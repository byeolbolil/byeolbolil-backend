package xyz.ncookie.stargazer.domain.recommend.dto.response;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonInclude;

import io.swagger.v3.oas.annotations.media.Schema;
import xyz.ncookie.stargazer.domain.recommend.model.LightCondition;
import xyz.ncookie.stargazer.domain.recommend.model.TravelEstimate;

@Schema(description = "한 좌표보다 어두우면서 차로 닿을 수 있는 곳. 실험 기능이다")
@JsonInclude(JsonInclude.Include.NON_NULL)
public record DarkerPlacesResponse(

	@Schema(description = "요청한 위도")
	double latitude,

	@Schema(description = "요청한 경도")
	double longitude,

	@Schema(description = "찾은 범위(km, 직선거리). 요청에 없으면 100", example = "100")
	int radiusKm,

	@Schema(description = "기준 좌표의 하늘 밝기(ALR)", example = "118.4")
	Double skyBrightness,

	@Schema(description = "기준 좌표의 하늘 밝기 등급", example = "URBAN")
	String skyClass,

	@Schema(description = "가까운 거리 구간의 답부터. 뒤로 갈수록 멀고 어둡다. 더 어두운 곳을 찾지 못하면 비어 있다")
	List<Place> places
) {

	@Schema(description = "더 어두운 곳 하나. 사람이 가 보고 고른 명소가 아니라 자료에서 찾은 자리다")
	@JsonInclude(JsonInclude.Include.NON_NULL)
	public record Place(

		@Schema(description = "위도. 주차장이 있으면 주차장, 없으면 도로 위의 한 점이다", example = "37.6712")
		double latitude,

		@Schema(description = "경도", example = "127.3051")
		double longitude,

		@Schema(description = "기준 좌표에서의 직선거리(km)", example = "23.4")
		double distanceKm,

		@Schema(description = "직선거리로 어림한 이동 시간(분). 밤 추천의 이동 시간과 같은 어림이다", example = "30")
		int travelMinutes,

		@Schema(description = "어느 거리 구간의 답인지(km). 이 거리 안에서 가장 어두운 곳이다. 범위의 1/10, 1/4, 1/2, "
			+ "전체(반올림) 가운데 하나로, 범위가 100이면 10, 25, 50, 100이다", example = "25")
		int withinKm,

		@Schema(description = "하늘 밝기(ALR)", example = "9.84")
		Double skyBrightness,

		@Schema(description = "하늘 밝기 등급", example = "RURAL")
		String skyClass,

		@Schema(description = "하늘 밝기가 남한 땅에서 몇 번째 칸으로 어두운지(1~100)", example = "71")
		Integer skyRank,

		@Schema(description = "이 자리 가까이에 주차장이 있는지")
		boolean parking,

		@Schema(description = "이 자리 가까이에 전망대가 있는지")
		boolean viewpoint,

		@Schema(description = "작은 도로가 지나는지. 거짓이면 큰 도로뿐이라 지나는 차가 잦을 수 있다")
		boolean smallRoad
	) {

		public static Place of(double latitude, double longitude, TravelEstimate travel, int withinKm,
			LightCondition light, boolean parking, boolean viewpoint, boolean smallRoad) {
			return new Place(round(latitude, 1e6), round(longitude, 1e6), round(travel.distanceKm(), 10),
				travel.minutes(), withinKm, SkyValues.brightness(light), SkyValues.className(light),
				SkyValues.rank(light), parking, viewpoint, smallRoad);
		}

		private static double round(double value, double scale) {
			return Math.round(value * scale) / scale;
		}
	}

	public static DarkerPlacesResponse of(double latitude, double longitude, int radiusKm, LightCondition light,
		List<Place> places) {
		return new DarkerPlacesResponse(latitude, longitude, radiusKm, SkyValues.brightness(light),
			SkyValues.className(light), places);
	}
}
