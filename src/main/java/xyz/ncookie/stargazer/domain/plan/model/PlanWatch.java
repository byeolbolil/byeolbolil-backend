package xyz.ncookie.stargazer.domain.plan.model;

import java.time.Instant;
import java.time.LocalDate;

import xyz.ncookie.stargazer.domain.recommend.model.RecommendationLevel;

/**
 * 알림을 정할 때 보는 계획의 값. 엔티티를 트랜잭션 밖으로 들고 나가지 않으려고 옮겨 둔다.
 *
 * @param lastToldLevel       마지막으로 알려 준 등급. 아직 알려 준 적이 없으면 null
 * @param lastToldWindowStart 그때의 맑은 시간 시작. 맑은 시간이 없었으면 null
 * @param lastChangeSentAt    마지막으로 바뀜을 알린 때. 없으면 null
 */
public record PlanWatch(
	Long planId,
	LocalDate date,
	String placeName,
	RecommendationLevel lastToldLevel,
	Instant lastToldWindowStart,
	Instant lastChangeSentAt
) {
}
