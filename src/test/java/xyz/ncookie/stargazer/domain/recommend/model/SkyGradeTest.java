package xyz.ncookie.stargazer.domain.recommend.model;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class SkyGradeTest {

	@ParameterizedTest(name = "하늘 밝기 {0} → {1}")
	@CsvSource({
		"0, MILKY_WAY_CLEAR", "0.33, MILKY_WAY_CLEAR", "1.99, MILKY_WAY_CLEAR",
		"2, MILKY_WAY", "9.99, MILKY_WAY",
		"10, BRIGHT_STARS", "50, BRIGHT_STARS", "500, BRIGHT_STARS"
	})
	@DisplayName("하늘 밝기만으로는 SkyClass의 경계 2와 10에서 나뉘고 경계값은 더 밝은 쪽이다")
	void skyBrightnessBoundaries(double skyBrightness, SkyGrade expected) {
		assertThat(SkyGrade.of(LightCondition.ofSky(skyBrightness))).isEqualTo(expected);
	}

	@ParameterizedTest(name = "하늘 밝기 {0}, 직접 보이는 불빛 {1} → {2}")
	@CsvSource({
		"1.5, 1.99, MILKY_WAY_CLEAR", "1.5, 2.0, MILKY_WAY",
		"5, 1.99, MILKY_WAY", "5, 2.0, BRIGHT_STARS",
		"20, 6.5, BRIGHT_STARS"
	})
	@DisplayName("지형 너머로 직접 보이는 불빛이 2 이상이면 한 단계 내리고, 맨 아래는 그대로다")
	void lightsInViewLowersOneStep(double skyBrightness, double lightsInView, SkyGrade expected) {
		assertThat(SkyGrade.of(new LightCondition(skyBrightness, 0.0, lightsInView))).isEqualTo(expected);
	}

	@ParameterizedTest(name = "둘레 레이디언스 {0} → {1}")
	@CsvSource({"9.99, MILKY_WAY_CLEAR", "10, BRIGHT_STARS"})
	@DisplayName("둘레 1km가 가로등으로 밝으면(10 이상) 하늘이 어두워도 맨 아래 단계다")
	void litSurroundings(double nearbyRadiance, SkyGrade expected) {
		assertThat(SkyGrade.of(new LightCondition(1.0, nearbyRadiance, null))).isEqualTo(expected);
	}

	@Test
	@DisplayName("직접 보이는 불빛을 계산해 두지 않은 곳은 하늘 밝기로만 정한다")
	void lightsInViewUnknown() {
		assertThat(SkyGrade.of(new LightCondition(1.5, 0.5, null))).isEqualTo(SkyGrade.MILKY_WAY_CLEAR);
	}

	@Test
	@DisplayName("하늘 밝기를 모르면 단계도 없다")
	void unknown() {
		assertThat(SkyGrade.of(LightCondition.UNKNOWN)).isNull();
		assertThat(SkyGrade.of(new LightCondition(null, 50.0, 5.0))).isNull();
	}
}
