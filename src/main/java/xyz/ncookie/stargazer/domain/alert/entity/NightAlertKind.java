package xyz.ncookie.stargazer.domain.alert.entity;

/**
 * 좋은 밤 알림의 종류. 같은 사람에게 같은 밤의 같은 종류는 한 번만 보낸다.
 */
public enum NightAlertKind {
	/** 20:00에 내일 밤이나 모레 밤을 미리 알린다 */
	PREVIEW,
	/** 15:00에 오늘 밤이 좋다고 알린다 */
	CONFIRM,
	/** 15:00에, 예고한 오늘 밤이 나빠졌다고 알린다 */
	CANCEL
}
