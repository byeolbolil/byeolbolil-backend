package xyz.ncookie.stargazer.domain.recommend.model;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class LightsViewTest {

	@ParameterizedTest(name = "중앙값 {0}, 최댓값 {1} → {2}")
	@CsvSource({
		"2.0, 2.0, DIRECT", "2.0, 50, DIRECT", "120, 230, DIRECT",
		"1.99, 2.0, PARTIAL", "0.08, 5.9, PARTIAL", "0, 2.0, PARTIAL",
		"1.99, 1.99, NONE", "0.04, 0.07, NONE", "0, 0, NONE"
	})
	@DisplayName("중앙값이 2 이상이면 DIRECT, 최댓값만 2 이상이면 PARTIAL이고 경계값 2는 보이는 쪽이다")
	void boundaries(double median, double max, LightsView expected) {
		assertThat(LightsView.of(median, max)).isEqualTo(expected);
	}
}
