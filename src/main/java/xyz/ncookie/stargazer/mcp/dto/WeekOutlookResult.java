package xyz.ncookie.stargazer.mcp.dto;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonInclude;

import xyz.ncookie.stargazer.domain.recommend.dto.response.NightRecommendationResponse;
import xyz.ncookie.stargazer.domain.recommend.dto.response.NightSkyViews;

/**
 * get_week_outlook의 결과. 한 장소의 오늘 밤부터 일곱 밤이다. 명소로 물었을 때만 이름과 주소, 종류, 통제 기간이 있다.
 *
 * @param areaName    좌표로 물었을 때 그 자리의 지역 이름(예: 강릉시 왕산면). 찾지 못하면 없다
 * @param url         날짜를 고르지 않은 그 장소의 웹 화면. 밤마다의 주소는 nights에 있다
 * @param ratingScale 밤마다의 rating의 전체 눈금. 웹 화면과 같은 별 세 개 눈금이다
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record WeekOutlookResult(
	Long spotId,
	String name,
	String address,
	String areaName,
	String kind,
	double latitude,
	double longitude,
	String skyGrade,
	Integer skyRank,
	String closedFrom,
	String closedUntil,
	String forecastSource,
	String forecastIssuedAt,
	String ratingScale,
	List<Night> nights,
	String url
) {

	@JsonInclude(JsonInclude.Include.NON_NULL)
	public record Night(
		String date,
		String level,
		String levelLabel,
		int stars,
		String rating,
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
