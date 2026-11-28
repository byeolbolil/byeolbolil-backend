package xyz.ncookie.stargazer.domain.report.entity;

/**
 * 예보에 없는 현장 사정. 후기마다 여럿을 고를 수 있다. 선언 순서대로 저장하고 내보낸다.
 * 저장해 둔 값을 이름으로 읽으므로 이름을 바꾸지 않는다.
 */
public enum ReportCondition {

	/** 가로등이 켜져 있었어요 */
	STREETLIGHTS,
	/** 차가 많았어요 */
	MANY_CARS,
	/** 길이 얼었어요 */
	ICY_ROAD,
	/** 화장실이 잠겨 있었어요 */
	RESTROOM_LOCKED
}
