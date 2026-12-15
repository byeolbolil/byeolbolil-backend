package xyz.ncookie.stargazer.domain.recommend.model;

import xyz.ncookie.stargazer.domain.recommend.engine.NightAssessmentEngine;

/**
 * 장소의 하늘을 국내에서 어두운 순서로 세 단계로 묶은 것. 지도와 목록에서 장소를 고르는 데 쓰고, 밤마다 바뀌지 않는다.
 * 점수와 추천 등급에는 쓰지 않는다.
 *
 * 정책: 경계는 문헌이 아니라 별볼일이 정한 값이다(docs/SCORING.md "광해", docs/decisions.md 2026-11-30 "명소의 하늘 등급").
 * 국내 순위(skyRank, 남한 땅을 하늘이 어두운 순서로 백 칸으로 나눈 것, {@code KoreaSkyRank})가 20 이하면 맨 위, 40 이하면
 * 가운데, 그 밖은 맨 아래다. 지금 순위표로 순위 20은 하늘 밝기(ALR) 2.99 이하, 40은 4.40 이하다.
 * 문헌의 경계(SkyClass의 2와 10)로 나누면 열린 관측지 46곳이 2, 40, 4곳으로 갈려 걸러 보기가 쓸모없어서, 사용자가
 * 2026-12-01에 국내 순위로 나누기로 정했다. 20과 40은 지금 명소가 셋으로 비슷하게 나뉘는 자리에서 골랐다.
 * 순위는 국내에서 어느 정도인지만 말하므로 이름에 은하수가 보인다는 약속을 담지 않는다.
 *
 * 아래 두 가지도 정책이다.
 * - 둘레 1km가 가로등과 건물로 밝은 곳은 순위와 상관없이 맨 아래 단계다. 밤 추천이 그런 곳을 "별 보기 아쉬워요"까지만
 *   주는 것과 같은 기준({@link NightAssessmentEngine#hasLitSurroundings})이다.
 * - 지형 너머로 직접 보이는 먼 불빛의 지수가 {@link NightAssessmentEngine#LIGHTS_IN_VIEW_STRONG} 이상이면 한 단계 내린다.
 *   밤 추천이 이 불빛의 감점을 끝까지 주는 값이고, 다녀온 사람이 아래 시가지 불빛이 그대로 들어온다고 한 부여 성흥산성(2.36)에
 *   맞춘 값이다.
 */
public enum SkyGrade {

	/** 국내 상위 20% 안의 어두운 하늘 */
	DARKEST,
	/** 국내 상위 40% 안의 어두운 하늘 */
	DARKER,
	/** 그 밖 */
	OTHER;

	/** 정책: 이 순위까지가 맨 위 단계 */
	static final int DARKEST_MAX_RANK = 20;
	/** 정책: 이 순위까지가 가운데 단계 */
	static final int DARKER_MAX_RANK = 40;

	/**
	 * @return 국내 순위를 모르면(하늘 밝기 자료가 없는 곳과 남한 밖) null
	 */
	public static SkyGrade of(LightCondition light) {
		Integer rank = light.skyRank();
		if (rank == null) {
			return null;
		}
		if (NightAssessmentEngine.hasLitSurroundings(light)) {
			return OTHER;
		}
		SkyGrade grade = rank <= DARKEST_MAX_RANK ? DARKEST : rank <= DARKER_MAX_RANK ? DARKER : OTHER;
		return hasStrongLightsInView(light) ? grade.lower() : grade;
	}

	private static boolean hasStrongLightsInView(LightCondition light) {
		return light.lightsInView() != null && light.lightsInView() >= NightAssessmentEngine.LIGHTS_IN_VIEW_STRONG;
	}

	private SkyGrade lower() {
		return values()[Math.min(ordinal() + 1, values().length - 1)];
	}
}
