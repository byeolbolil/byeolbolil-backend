package xyz.ncookie.stargazer.mcp;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class SiteLinksTest {

	private static final LocalDate NIGHT = LocalDate.of(2026, 12, 13);

	private final SiteLinks links = new SiteLinks("https://www.byeolbolil.com");

	@Test
	@DisplayName("명소는 날짜가 있으면 그 밤을, 없으면 명소만 연다")
	void spot() {
		assertThat(links.spot(1, NIGHT)).isEqualTo("https://www.byeolbolil.com/s/1/2026-12-13?ref=mcp");
		assertThat(links.spot(1, null)).isEqualTo("https://www.byeolbolil.com/s/1?ref=mcp");
	}

	@Test
	@DisplayName("좌표는 소수 넷째 자리에서 반올림하고 끝의 0을 뗀다")
	void point() {
		assertThat(links.point(37.62633, 128.73942, NIGHT))
			.isEqualTo("https://www.byeolbolil.com/at/37.6263,128.7394/2026-12-13?ref=mcp");
		assertThat(links.point(37.5, 128.51, null)).isEqualTo("https://www.byeolbolil.com/at/37.5,128.51?ref=mcp");
		assertThat(links.point(37.00005, 127.0, null)).isEqualTo("https://www.byeolbolil.com/at/37.0001,127?ref=mcp");
	}

	@Test
	@DisplayName("주소 끝의 /는 한 번만 쓴다")
	void trailingSlash() {
		SiteLinks slashed = new SiteLinks("https://www.byeolbolil.com/");

		assertThat(slashed.home()).isEqualTo("https://www.byeolbolil.com/?ref=mcp");
		assertThat(slashed.spot(7, null)).isEqualTo("https://www.byeolbolil.com/s/7?ref=mcp");
	}
}
