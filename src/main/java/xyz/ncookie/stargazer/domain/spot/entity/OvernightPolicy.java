package xyz.ncookie.stargazer.domain.spot.entity;

/**
 * 명소에서 밤을 새울 수 있는지. 국립공원, 도립공원, 군립공원 안의 명소는 자연공원법에 따라 야영과 취사가
 * 지정된 장소에서만 된다(docs/decisions.md "명소 편의 정보").
 */
public enum OvernightPolicy {

	/** 차박이 된다는 근거가 있다 */
	CAR_CAMPING_OK,

	/** 야영과 취사가 안 된다는 근거가 있다 */
	NO_CAMPING_COOKING,

	/** 확인하지 못했다. 화면에 보여 주지 않는다 */
	UNKNOWN
}
