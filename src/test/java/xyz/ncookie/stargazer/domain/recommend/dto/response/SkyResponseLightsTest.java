package xyz.ncookie.stargazer.domain.recommend.dto.response;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import xyz.ncookie.stargazer.domain.skylight.model.LightsInView;

class SkyResponseLightsTest {

	@ParameterizedTest(name = "{0} → {1}")
	@CsvSource({
		"0.0102, 0.01", "0.0815, 0.08", "0.743, 0.74", "4.688, 4.69",
		"1.9545, 1.95", "2.0467, 2.05", "9.994, 9.99",
		"10.4, 10", "13.6, 14", "123.3, 120", "234.98, 230", "235.0, 240", "598.6, 600"
	})
	@DisplayName("10 아래는 소수 둘째 자리, 10 이상은 유효숫자 두 자리로 반올림한다")
	void rounding(double value, double expected) {
		assertThat(SkyResponse.Lights.round(value)).isEqualTo(expected);
	}

	@Test
	@DisplayName("2.0 바로 아래 코드의 값은 1.95로 보여서 DIRECT가 아닌 것과 어긋나지 않는다")
	void justBelowStrong() {
		// export_lights.py의 코드 114와 115의 가운데 값. 코드 경계가 2.0이다
		SkyResponse.Lights below = SkyResponse.Lights.of(new LightsInView(1.9545, 1.9545));
		SkyResponse.Lights above = SkyResponse.Lights.of(new LightsInView(2.0467, 2.0467));

		assertThat(below).isEqualTo(new SkyResponse.Lights(1.95, 1.95, "NONE"));
		assertThat(above).isEqualTo(new SkyResponse.Lights(2.05, 2.05, "DIRECT"));
	}
}
