package xyz.ncookie.stargazer.mcp.dto;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonInclude;

import xyz.ncookie.stargazer.domain.recommend.dto.response.NightRecommendationResponse;
import xyz.ncookie.stargazer.domain.recommend.dto.response.NightSkyViews;

/**
 * get_week_outlook의 결과. 한 장소의 오늘 밤부터 일곱 밤이다. 명소로 물었을 때만 이름과 주소, 종류, 통제 기간이 있다.
 *
 * @param url 날짜를 고르지 않은 그 장소의 웹 화면. 밤마다의 주소는 nights에 있다
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record WeekOutlookResult(
	Long spotId,
	String name,
	String address,
	String kind,
	double latitude,
	double longitude,
	String skyGrade,
	Integer skyRank,
	String closedFrom,
	String closedUntil,
	String forecastSource,
	String forecastIssuedAt,
	List<Night> nights,
	String url
) {

	@JsonInclude(JsonInclude.Include.NON_NULL)
	public record Night(
		String date,
		String level,
		String levelLabel,
		String pattern,
		@JsonInclude(JsonInclude.Include.NON_EMPTY)
		List<String> notes,
		NightRecommendationResponse.Window bestWindow,
		NightRecommendationResponse.Moon moon,
		NightSkyViews.MilkyWay milkyWay,
		@JsonInclude(JsonInclude.Include.NON_EMPTY)
		List<NightSkyViews.Event> events,
		String url
	) {}
}
