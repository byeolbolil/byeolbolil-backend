package xyz.ncookie.stargazer.domain.media.entity;

/**
 * 신고 사유. 내용 자체가 부적절할 때만 받는다. 장비나 글이 실제와 다르다는 것으로는 받지 않는다
 * (docs/decisions.md 2026-11-29 "사진과 영상 후기").
 */
public enum FlagReason {

	/** 이 장소나 밤하늘과 관계없는 사진 */
	UNRELATED,
	/** 광고 */
	AD,
	/** 욕설 */
	ABUSE,
	/** 불쾌한 사진 */
	OFFENSIVE
}
