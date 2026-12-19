package xyz.ncookie.stargazer.domain.plan.model;

/**
 * 계획 알림의 종류. 푸시 본문의 kind로 그대로 나간다.
 */
public enum PlanNoticeKind {
	/** 마지막으로 알린 것과 예보가 달라졌다 */
	PLAN_CHANGED,
	/** 전날 20:00의 예고 */
	PLAN_PREVIEW,
	/** 그날 15:00의 확정 */
	PLAN_CONFIRM,
	/** 다음 날 12:00의 피드백 요청 */
	PLAN_FEEDBACK
}
