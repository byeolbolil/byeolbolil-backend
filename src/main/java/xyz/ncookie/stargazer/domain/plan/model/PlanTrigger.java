package xyz.ncookie.stargazer.domain.plan.model;

/**
 * 계획을 다시 평가하는 까닭.
 */
public enum PlanTrigger {
	/** 새 모델 실행이 나왔다. 바뀐 게 있으면 알린다 */
	FORECAST,
	/** 08:00. 밤사이 미뤄 둔 바뀜을 그때의 예보로 한 번 알린다 */
	MORNING,
	/** 전날 20:00. 바뀌지 않았어도 알린다 */
	PREVIEW,
	/** 그날 15:00. 바뀌지 않았어도 알린다 */
	CONFIRM
}
