package xyz.ncookie.stargazer.domain.plan.entity;

/**
 * 계획의 밤 평가를 적어 둔 때. 피드백을 받으면 마지막 것을 함께 남겨, 앱이 무엇을 말했는지와 견줄 수 있게 한다.
 *
 * CREATED는 계획을 만들거나 날짜나 장소를 바꿨을 때, DAY_OF는 그날 15:00에 알림과 상관없이 적는다.
 * 나머지는 그 종류의 알림을 보낸 때다.
 */
public enum PlanSnapshotKind {
	CREATED,
	PLAN_CHANGED,
	PLAN_PREVIEW,
	PLAN_CONFIRM,
	DAY_OF
}
