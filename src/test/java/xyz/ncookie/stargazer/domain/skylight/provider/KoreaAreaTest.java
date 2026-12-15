package xyz.ncookie.stargazer.domain.skylight.provider;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * 클래스패스의 실제 경계를 읽는다. 국경에 가까운 곳과 먼 섬을 본다.
 */
class KoreaAreaTest {

	private final KoreaArea area = new KoreaArea();

	@ParameterizedTest(name = "{0}은 국내다")
	@CsvSource({
		"서울시청, 37.5665, 126.978",
		"백령도, 37.95, 124.67",
		"연평도, 37.66, 125.70",
		"강화 북쪽 끝, 37.825, 126.43",
		"고성 통일전망대, 38.586, 128.375",
		"울릉도, 37.50, 130.87",
		"독도, 37.24, 131.87",
		"부산 오륙도, 35.09, 129.13",
		"거문도, 34.03, 127.31",
		"가거도, 34.07, 125.12",
		"마라도, 33.117, 126.268"
	})
	void inside(String name, double lat, double lon) {
		assertThat(area.contains(lat, lon)).isTrue();
	}

	@ParameterizedTest(name = "{0}은 국내가 아니다")
	@CsvSource({
		"규슈 기쿠치 북쪽, 33.123, 130.772",
		"후쿠오카, 33.59, 130.40",
		"대마도 북쪽, 34.65, 129.40",
		"대마도 남쪽, 34.20, 129.29",
		"고토 열도, 32.70, 128.80",
		"개성, 37.97, 126.55"
	})
	void outside(String name, double lat, double lon) {
		assertThat(area.contains(lat, lon)).isFalse();
	}
}
