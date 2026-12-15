package xyz.ncookie.stargazer.mcp.dto;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonInclude;

import xyz.ncookie.stargazer.domain.recommend.dto.response.NightRecommendationResponse;
import xyz.ncookie.stargazer.domain.recommend.dto.response.NightSkyViews;

/**
 * recommend_stargazing_spots의 결과. 밤 추천 응답에서 모델이 답하는 데 쓰는 값만 골랐다.
 * 시간별 조건, 참고 링크, 영상, 서는 자리, 편의 정보는 웹 화면이 보여 주므로 싣지 않고 url로 넘긴다.
 *
 * @param date           고른 밤. 여러 밤을 물었으면 첫 밤
 * @param endDate        여러 밤을 물었을 때의 마지막 밤. 하룻밤이면 없다
 * @param skip           여러 밤을 물었는데 나갈 만한 밤이 하나도 없을 때의 안내. 그 밖에는 없다
 * @param candidateCount 그 밤의 후보 명소 수
 * @param evaluatedCount 예보를 받아 평가한 명소 수
 * @param siteUrl        웹 화면의 첫 화면
 * @param ratingScale    rating의 전체 눈금. 웹 화면과 같은 별 세 개 눈금이다
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record RecommendSpotsResult(
	String date,
	String endDate,
	Skip skip,
	int candidateCount,
	int evaluatedCount,
	int excludedByTravelCount,
	String forecastSource,
	String forecastIssuedAt,
	String ratingScale,
	List<Place> places,
	@JsonInclude(JsonInclude.Include.NON_EMPTY)
	List<ClosedPlace> closedPlaces,
	String siteUrl
) {

	/**
	 * 이번에는 쉬고 다음 기회를 보라는 안내. 글은 카드에 그대로 나간다.
	 *
	 * @param reason        왜 나갈 만하지 않은지
	 * @param next          다음 기회가 언제인지. 찾지 못하면 없다
	 * @param nextGoodNight 예보가 닿는 밤 가운데 다음으로 나갈 만한 밤
	 * @param darkFrom      nextGoodNight가 없을 때, 달이 방해하지 않는 다음 기간의 첫 밤. 날씨는 아직 모른다
	 * @param darkUntil     그 기간의 마지막 밤
	 * @param forecastFrom  darkFrom 밤의 예보를 볼 수 있는 첫날
	 */
	@JsonInclude(JsonInclude.Include.NON_NULL)
	public record Skip(
		String reason,
		String next,
		String nextGoodNight,
		String darkFrom,
		String darkUntil,
		String forecastFrom
	) {}

	/** @param date 여러 밤을 물었을 때 이 장소의 가장 좋은 밤. 하룻밤이면 없다 */
	@JsonInclude(JsonInclude.Include.NON_NULL)
	public record Place(
		int rank,
		String date,
		Long spotId,
		String name,
		String address,
		String viewpoint,
		String description,
		String caution,
		String level,
		String levelLabel,
		int stars,
		String rating,
		String pattern,
		@JsonInclude(JsonInclude.Include.NON_EMPTY)
		List<String> notes,
		NightRecommendationResponse.Window bestWindow,
		NightRecommendationResponse.Travel travel,
		String skyGrade,
		Integer skyRank,
		MoonView moon,
		NightSkyViews.MilkyWay milkyWay,
		@JsonInclude(JsonInclude.Include.NON_EMPTY)
		List<NightSkyViews.Event> events,
		String url
	) {}

	/** 그 밤(여러 밤이면 그 사이 내내)에 길이 막혀 후보에서 뺀 명소 */
	public record ClosedPlace(String name, String closedFrom, String closedUntil) {}
}
