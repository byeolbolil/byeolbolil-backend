package xyz.ncookie.stargazer.domain.recommend.dto.response;

import xyz.ncookie.stargazer.domain.recommend.model.LightCondition;

/**
 * 한 장소의 하늘 값. 이번 주 응답(WeekOutlookResponse.Place)의 같은 이름 필드와 같은 값이고, 자료가 없으면 null이다.
 * 예보를 쓰지 않으므로 예보를 받지 못했거나 지난 밤이어도 구할 수 있다.
 */
public record PlaceSky(Double skyBrightness, String skyClass, Integer skyRank, String skyGrade) {

	public static final PlaceSky UNKNOWN = new PlaceSky(null, null, null, null);

	public static PlaceSky of(LightCondition light) {
		return new PlaceSky(SkyValues.brightness(light), SkyValues.className(light), SkyValues.rank(light),
			SkyValues.gradeName(light));
	}

	/** 이번 주 응답에 이미 실린 값 */
	public static PlaceSky of(WeekOutlookResponse.Place place) {
		return new PlaceSky(place.skyBrightness(), place.skyClass(), place.skyRank(), place.skyGrade());
	}
}
