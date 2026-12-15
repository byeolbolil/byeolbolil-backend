package xyz.ncookie.stargazer.domain.recommend.dto.response;

import java.util.List;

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
 */
public record BestNightsResponse(
	String startDate,
	String endDate,
	int candidateCount,
	int evaluatedCount,
	int excludedByTravelCount,
	List<Pick> picks,
	List<NightRecommendationResponse.ClosedPlace> closedPlaces
) {

	/**
	 * @param date  그 장소의 가장 좋은 밤
	 * @param place 그 밤의 추천
	 */
	public record Pick(String date, NightRecommendationResponse.Place place) {}
}
