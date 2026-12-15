package xyz.ncookie.stargazer.domain.recommend.dto.response;

import java.time.LocalDate;
import java.util.List;

import xyz.ncookie.stargazer.domain.recommend.model.DarkPeriod;

/**
 * 여러 밤에 걸친 장소별 추천. 장소마다 그 사이의 가장 좋은 밤 하나를 골랐고, 첫 번째가 가장 좋은 곳이다.
 * REST로는 열지 않고 MCP 도구가 쓴다.
 *
 * @param startDate             첫 밤
 * @param endDate               마지막 밤(그날 포함). 예보가 닿는 마지막 밤까지로 줄인 값이다
 * @param candidateCount        그 사이에 하룻밤이라도 갈 수 있는 후보 장소 수
 * @param evaluatedCount        예보를 받아 평가한 장소 수
 * @param excludedByTravelCount 이동 시간 한도를 넘어 뺀 장소 수
 * @param closedPlaces          그 사이 내내 길이 막혀 뺀 명소
 * @param skip                  나갈 만한 밤이 하나도 없을 때의 까닭과 다음 기회. 그런 밤이 있거나 장소가 없으면 null
 */
public record BestNightsResponse(
	String startDate,
	String endDate,
	int candidateCount,
	int evaluatedCount,
	int excludedByTravelCount,
	List<Pick> picks,
	List<NightRecommendationResponse.ClosedPlace> closedPlaces,
	Skip skip
) {

	/**
	 * @param date  그 장소의 가장 좋은 밤
	 * @param place 그 밤의 추천
	 */
	public record Pick(String date, NightRecommendationResponse.Place place) {}

	/**
	 * @param brightMoon    별 보기 좋아요 등급의 밤은 있지만 모두 달이 밝으면 true, 구름 때문이면 false
	 * @param nextGoodNight 마지막 밤 뒤로 예보가 닿는 밤 가운데 처음으로 나갈 만한 밤. 없으면 null
	 * @param darkPeriod    예보가 닿지 않는 날 가운데 달이 방해하지 않는 첫 기간. nextGoodNight가 있으면 null
	 * @param forecastFrom  darkPeriod의 첫 밤이 예보에 들어오는 날. darkPeriod가 없으면 null
	 */
	public record Skip(boolean brightMoon, LocalDate nextGoodNight, DarkPeriod darkPeriod, LocalDate forecastFrom) {}
}
