package xyz.ncookie.stargazer.domain.report.entity;

/**
 * 다녀온 밤이 어땠는지. 후기마다 하나를 고른다. 구름 때문인지 장소 때문인지를 가를 수 있게 나눴다
 * (docs/decisions.md 2026-11-27 "관측 후기: 글 없이 고르는 것만 받는다").
 */
public enum ReportOutcome {

	/** 잘 보였어요 */
	CLEAR,
	/** 그럭저럭 보였어요 */
	PARTLY,
	/** 구름에 가렸어요 */
	CLOUDED,
	/** 들어가지 못했어요 */
	NO_ACCESS
}
