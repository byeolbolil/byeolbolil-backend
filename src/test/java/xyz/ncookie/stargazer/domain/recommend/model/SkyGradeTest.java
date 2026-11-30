package xyz.ncookie.stargazer.domain.recommend.model;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class SkyGradeTest {

	/** 하늘 밝기는 단계에 쓰지 않으므로 아무 값이나 둔다 */
	private static LightCondition ranked(int rank, double nearbyRadiance, Double lightsInView) {
		return new LightCondition(3.0, nearbyRadiance, lightsInView, rank);
	}

	@ParameterizedTest(name = "국내 순위 {0} → {1}")
	@CsvSource({
		"1, DARKEST", "20, DARKEST",
		"21, DARKER", "40, DARKER",
		"41, OTHER", "100, OTHER"
	})
	@DisplayName("국내 순위 20까지 맨 위, 40까지 가운데이고 경계값은 어두운 쪽 단계다")
	void rankBoundaries(int rank, SkyGrade expected) {
		assertThat(SkyGrade.of(ranked(rank, 0.0, null))).isEqualTo(expected);
	}

	@ParameterizedTest(name = "순위 {0}, 직접 보이는 불빛 {1} → {2}")
	@CsvSource({
		"10, 1.99, DARKEST", "10, 2.0, DARKER",
		"30, 1.99, DARKER", "30, 2.0, OTHER",
		"60, 6.5, OTHER"
	})
	@DisplayName("지형 너머로 직접 보이는 불빛이 2 이상이면 한 단계 내리고, 맨 아래는 그대로다")
	void lightsInViewLowersOneStep(int rank, double lightsInView, SkyGrade expected) {
		assertThat(SkyGrade.of(ranked(rank, 0.0, lightsInView))).isEqualTo(expected);
	}

	@ParameterizedTest(name = "둘레 레이디언스 {0} → {1}")
	@CsvSource({"9.99, DARKEST", "10, OTHER"})
	@DisplayName("둘레 1km가 가로등으로 밝으면(10 이상) 순위가 높아도 맨 아래 단계다")
	void litSurroundings(double nearbyRadiance, SkyGrade expected) {
		assertThat(SkyGrade.of(ranked(5, nearbyRadiance, null))).isEqualTo(expected);
	}

	@Test
	@DisplayName("직접 보이는 불빛을 계산해 두지 않은 곳은 순위로만 정한다")
	void lightsInViewUnknown() {
		assertThat(SkyGrade.of(ranked(15, 0.5, null))).isEqualTo(SkyGrade.DARKEST);
	}

	@Test
	@DisplayName("국내 순위를 모르면 단계도 없다")
	void unknown() {
		assertThat(SkyGrade.of(LightCondition.UNKNOWN)).isNull();
		assertThat(SkyGrade.of(new LightCondition(3.0, 0.0, null))).isNull();
	}
}
