package xyz.ncookie.stargazer.mcp;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import xyz.ncookie.stargazer.domain.recommend.dto.response.NightRecommendationResponse;
import xyz.ncookie.stargazer.mcp.dto.MoonView;

class MoonViewTest {

	@ParameterizedTest
	@CsvSource({
		"0.02, true, 달이 거의 없는 그믐", "0.03, true, 초승달", "0.34, false, 그믐달", "0.35, true, 상현달", "0.64, false, 하현달",
		"0.65, true, 차오르는 달", "0.84, false, 기우는 달", "0.85, true, 보름에 가까운 달", "0.96, false, 보름에 가까운 달", "0.97, true, 보름달"
	})
	@DisplayName("달은 밝은 면의 비율 대신 흔히 쓰는 이름으로 적는다")
	void phase(double fraction, boolean waxing, String name) {
		assertThat(MoonView.of(new NightRecommendationResponse.Moon(fraction, waxing, null, null)).phase()).isEqualTo(name);
	}
}
