package xyz.ncookie.stargazer.mcp.dto;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonInclude;

import xyz.ncookie.stargazer.domain.recommend.dto.response.NightRecommendationResponse;
import xyz.ncookie.stargazer.domain.recommend.dto.response.NightSkyViews;

/**
 * get_upcoming_sky_events의 결과. 위치를 보냈으면 그 자리에서 보이는 구간과 그 밤의 달이 함께 실린다.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record SkyEventsResult(
	String startDate,
	Double latitude,
	Double longitude,
	List<Item> events,
	String siteUrl
) {

	/**
	 * @param night          보라고 권하는 밤이 시작하는 날짜
	 * @param withinForecast 그 밤이 예보가 닿는 7일 안에 드는지. 참이면 recommend_stargazing_spots로 그 밤을 물을 수 있다
	 */
	@JsonInclude(JsonInclude.Include.NON_NULL)
	public record Item(
		String night,
		boolean withinForecast,
		NightSkyViews.Event event,
		NightRecommendationResponse.Moon moon
	) {}
}
