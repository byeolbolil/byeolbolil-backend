package xyz.ncookie.stargazer.domain.plan.entity;

/**
 * 계획의 상태. 지난 밤인지는 날짜로 정하므로 따로 두지 않는다. 취소한 계획은 목록과 알림에서 빠진다.
 */
public enum PlanStatus {
	PLANNED,
	CANCELLED
}
