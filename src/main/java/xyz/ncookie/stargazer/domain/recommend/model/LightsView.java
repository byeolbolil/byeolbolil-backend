package xyz.ncookie.stargazer.domain.recommend.model;

import xyz.ncookie.stargazer.domain.recommend.engine.NightAssessmentEngine;

/**
 * 지도에서 고른 자리(약 300m 칸)에서 먼 불빛이 얼마나 바로 보이는지. 칸 안 100m 값의 중앙값과 최댓값으로 가른다.
 * 보여 주기만 하고 밤 평가와 하늘 등급에는 쓰지 않는다.
 *
 * 경계는 밤 평가가 끝까지 감점하는 {@link NightAssessmentEngine#LIGHTS_IN_VIEW_STRONG}을 그대로 쓴다.
 * 최댓값만 그 값을 넘으면 PARTIAL로 두는 것은 정책이다. 근거 자료가 없고, 칸 안에서 자리에 따라 시내 불빛이 바로
 * 보이는 곳이 있다는 것을 알리려는 규칙이다(docs/SCORING.md "직접 보이는 불빛").
 */
public enum LightsView {

	/** 칸의 대부분에서 먼 불빛이 바로 보인다 */
	DIRECT,
	/** 칸 안의 어떤 자리에서는 먼 불빛이 바로 보인다 */
	PARTIAL,
	/** 칸 어디서도 먼 불빛이 거의 가려진다 */
	NONE;

	public static LightsView of(double median, double max) {
		if (median >= NightAssessmentEngine.LIGHTS_IN_VIEW_STRONG) {
			return DIRECT;
		}
		return (max >= NightAssessmentEngine.LIGHTS_IN_VIEW_STRONG) ? PARTIAL : NONE;
	}
}
