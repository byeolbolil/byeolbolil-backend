package xyz.ncookie.stargazer.domain.spot.entity;

/**
 * 명소의 화장실. 예와 아니오만으로는 "밤에는 잠김"과 "모름"을 담지 못해 네 값으로 나눴다.
 * 근거는 docs/decisions.md "명소 편의 정보"와 docs/issues/spots-amenities.md에 있다.
 */
public enum RestroomStatus {

	/** 화장실이 있다는 근거가 있다. 밤에 잠그는지 따로 확인한 곳이 아니면 이 값이다 */
	AVAILABLE,

	/** 있지만 밤에는 닫혀 있다 */
	LOCKED_AT_NIGHT,

	/** 없다 */
	NONE,

	/** 확인하지 못했다. 화면에 보여 주지 않는다 */
	UNKNOWN
}
