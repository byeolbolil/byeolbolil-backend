package xyz.ncookie.stargazer.mcp;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

import xyz.ncookie.stargazer.domain.recommend.model.RecommendationLevel;

class LevelRatingTest {

	@Test
	void 웹_화면과_같이_별_세_개_눈금으로_적고_NO는_구름으로_적는다() {
		assertThat(LevelRating.rating(RecommendationLevel.STRONG)).isEqualTo("★★★");
		assertThat(LevelRating.rating(RecommendationLevel.GOOD)).isEqualTo("★★☆");
		assertThat(LevelRating.rating(RecommendationLevel.MAYBE)).isEqualTo("★☆☆");
		assertThat(LevelRating.rating(RecommendationLevel.NO)).isEqualTo("☁");
	}

	@Test
	void 눈금은_맨_위_등급부터_등급_이름과_함께_적는다() {
		assertThat(LevelRating.SCALE)
			.isEqualTo("★★★ 별 보기 아주 좋아요 · ★★☆ 별 보기 좋아요 · ★☆☆ 별 보기 아쉬워요 · ☁ 별 보기 어려워요");
	}

	@Test
	void 별의_수는_등급_순서를_따른다() {
		assertThat(RecommendationLevel.NO.stars()).isZero();
		assertThat(RecommendationLevel.MAYBE.stars()).isEqualTo(1);
		assertThat(RecommendationLevel.GOOD.stars()).isEqualTo(2);
		assertThat(RecommendationLevel.STRONG.stars()).isEqualTo(RecommendationLevel.MAX_STARS);
	}
}
