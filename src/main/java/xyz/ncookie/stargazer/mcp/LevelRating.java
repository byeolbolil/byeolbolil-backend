package xyz.ncookie.stargazer.mcp;

import java.util.Arrays;
import java.util.Comparator;
import java.util.stream.Collectors;

import xyz.ncookie.stargazer.domain.recommend.model.RecommendationLevel;

/**
 * 등급을 글로 보여 주는 별 눈금. 웹 화면이 등급을 별 세 개 가운데 몇 개로 그리므로(NO는 구름), 도구 결과에도 같은 눈금을 싣는다.
 * 모델이 "좋아요"처럼 이름을 줄여 적으면 맨 위 등급으로 읽히고 화면과 어긋났던 일이 있어서 둔다.
 */
final class LevelRating {

	static final String FILLED = "★";
	static final String EMPTY = "☆";
	/** 별을 하나도 채우지 못하는 밤. 화면이 별 대신 구름을 그리는 것과 맞춘다 */
	static final String CLOUD = "☁";

	/** 맨 위 등급부터 한 줄로 적은 전체 눈금 */
	static final String SCALE = Arrays.stream(RecommendationLevel.values())
		.sorted(Comparator.comparingInt(RecommendationLevel::stars).reversed())
		.map(level -> rating(level) + " " + level.label())
		.collect(Collectors.joining(" · "));

	private LevelRating() {
	}

	/** ★★☆ 같은 글. 별이 없으면 구름 */
	static String rating(RecommendationLevel level) {
		if (level.stars() == 0) {
			return CLOUD;
		}
		return FILLED.repeat(level.stars()) + EMPTY.repeat(RecommendationLevel.MAX_STARS - level.stars());
	}
}
