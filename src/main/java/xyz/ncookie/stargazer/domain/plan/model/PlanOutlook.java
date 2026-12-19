package xyz.ncookie.stargazer.domain.plan.model;

import java.time.Instant;
import java.time.LocalDate;

import xyz.ncookie.stargazer.domain.recommend.model.RecommendationLevel;

/**
 * 지금 예보로 본 계획의 밤. 예보를 받지 못했거나 길이 막힌 밤은 이 값이 없다.
 *
 * @param level       그 밤의 등급
 * @param windowStart 맑은 시간 시작. 없으면 null
 * @param nightEnd    이 뒤로는 알리지 않는 때. 맑은 시간이 끝나는 때, 맑은 시간이 없으면 어두운 시간이 끝나는 때다
 * @param betterNight 같은 곳에서 이 밤보다 등급이 높은 다른 밤. 없으면 null
 * @param departAt    출발지가 있을 때 맑은 시간 시작에 닿으려면 떠날 때. 없으면 null
 */
public record PlanOutlook(
	RecommendationLevel level,
	Instant windowStart,
	Instant nightEnd,
	LocalDate betterNight,
	Instant departAt
) {
}
