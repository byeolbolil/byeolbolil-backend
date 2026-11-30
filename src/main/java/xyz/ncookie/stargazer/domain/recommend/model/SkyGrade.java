package xyz.ncookie.stargazer.domain.recommend.model;

import xyz.ncookie.stargazer.domain.recommend.engine.NightAssessmentEngine;

/**
 * 장소의 하늘을 세 단계로 묶은 것. 지도와 목록에서 장소를 고르는 데 쓰고, 밤마다 바뀌지 않는다. 점수 계산에는 쓰지 않는다.
 *
 * 경계는 새로 정하지 않고 {@link SkyClass}의 경계를 그대로 묶었다. 출처도 거기에 있다.
 * - ALR 2 미만(SkyClass의 NATURAL, DARK): Duriscoe et al., JQSRT 214, 133 (2018) 표 3이 미국 국립공원관리청의
 *   "보통" 이하로 두고 Bortle 1~4에 묶은 구간이다. Bortle 4는 "은하수가 여전히 인상적"이다.
 * - ALR 2 이상 10 미만(RURAL): 같은 표의 Bortle 5 구간이다. 은하수가 머리 위에서는 보이지만 바랜 듯하다.
 * - ALR 10 이상(SUBURBAN, URBAN): Falchi et al., Science Advances 2, e1600377 (2016)의 은하수 가시 한계(천정 인공 밝기
 *   688 µcd/m²)를 Duriscoe et al. 2018이 ALR로 옮긴 어림값이다. 은하수가 보이지 않는다.
 *
 * 아래 두 가지는 정책이다(docs/SCORING.md "광해", docs/decisions.md 2026-11-30 "명소의 하늘 등급").
 * - 둘레 1km가 가로등과 건물로 밝은 곳은 하늘 밝기와 상관없이 맨 아래 단계다. 밤 추천이 그런 곳을 "별 보기 아쉬워요"까지만
 *   주는 것과 같은 기준({@link NightAssessmentEngine#hasLitSurroundings})이다.
 * - 지형 너머로 직접 보이는 먼 불빛의 지수가 {@link NightAssessmentEngine#LIGHTS_IN_VIEW_STRONG} 이상이면 한 단계 내린다.
 *   밤 추천이 이 불빛의 감점을 끝까지 주는 값이고, 다녀온 사람이 아래 시가지 불빛이 그대로 들어온다고 한 부여 성흥산성(2.36)에
 *   맞춘 값이다. 근거 자료는 없다.
 */
public enum SkyGrade {

	/** 은하수가 잘 보이는 곳 */
	MILKY_WAY_CLEAR,
	/** 은하수가 보이는 곳. 머리 위에서는 보이지만 지평선 쪽은 불빛에 묻힌다 */
	MILKY_WAY,
	/** 밝은 별과 별자리 위주로 보이는 곳 */
	BRIGHT_STARS;

	/**
	 * @return 하늘 밝기를 모르면 null
	 */
	public static SkyGrade of(LightCondition light) {
		SkyClass skyClass = light.skyClass();
		if (skyClass == null) {
			return null;
		}
		if (NightAssessmentEngine.hasLitSurroundings(light)) {
			return BRIGHT_STARS;
		}
		SkyGrade grade = switch (skyClass) {
			case NATURAL, DARK -> MILKY_WAY_CLEAR;
			case RURAL -> MILKY_WAY;
			case SUBURBAN, URBAN -> BRIGHT_STARS;
		};
		return hasStrongLightsInView(light) ? grade.lower() : grade;
	}

	private static boolean hasStrongLightsInView(LightCondition light) {
		return light.lightsInView() != null && light.lightsInView() >= NightAssessmentEngine.LIGHTS_IN_VIEW_STRONG;
	}

	private SkyGrade lower() {
		return values()[Math.min(ordinal() + 1, values().length - 1)];
	}
}
