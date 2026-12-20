package xyz.ncookie.stargazer.domain.skylight.provider;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.zip.GZIPOutputStream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import xyz.ncookie.stargazer.domain.skylight.model.LightsInView;

class LightsGridTest {

	@Nested
	@DisplayName("테스트가 만든 작은 격자")
	class Small {

		// 두 줄 세 칸. 북쪽 끝 38°, 서쪽 끝 127°, 간격 1°. 코드 c는 10^(-2 + c / 100)로 읽혀서(아래 경계 -2, 폭 0.01)
		// 코드 200이 1, 210이 10^0.1, 0이 0.01이다. 255는 값 없음
		private static final byte[] MEDIAN = {(byte) 200, (byte) 100, (byte) 255, 0, (byte) 254, (byte) 10};
		private static final byte[] MAX = {(byte) 210, (byte) 255, (byte) 255, 0, (byte) 254, (byte) 20};

		private final LightsGrid grid = grid(file("SKYL", 1, 2, 3, 2, MEDIAN, MAX));

		@Test
		@DisplayName("칸 안의 어느 자리든 그 칸의 코드 가운데 값을 준다")
		void cellValue() {
			LightsInView northWest = grid.lookup(37.5, 127.5).orElseThrow();

			assertThat(northWest.median()).isCloseTo(1.0, within(1e-12));
			assertThat(northWest.max()).isCloseTo(Math.pow(10, 0.1), within(1e-12));
			assertThat(grid.lookup(37.01, 127.99).orElseThrow()).isEqualTo(northWest);
		}

		@Test
		@DisplayName("칸의 북쪽과 서쪽 경계는 그 칸에, 남쪽과 동쪽 경계는 이웃 칸에 든다")
		void cellEdges() {
			assertThat(grid.lookup(38.0, 127.0).orElseThrow().median()).isCloseTo(1.0, within(1e-12));
			// 북쪽 줄과 남쪽 줄의 경계(37°)는 남쪽 줄이다
			assertThat(grid.lookup(37.0, 127.5).orElseThrow().median()).isCloseTo(0.01, within(1e-12));
			// 맨 남동쪽 칸
			assertThat(grid.lookup(36.0001, 129.9999).orElseThrow().median()).isCloseTo(Math.pow(10, -1.9), within(1e-12));
		}

		@Test
		@DisplayName("가장 낮은 코드와 가장 높은 코드도 값이다")
		void extremeCodes() {
			assertThat(grid.lookup(36.5, 127.5).orElseThrow().median()).isCloseTo(0.01, within(1e-12));
			assertThat(grid.lookup(36.5, 128.5).orElseThrow().max()).isCloseTo(Math.pow(10, 0.54), within(1e-12));
		}

		@Test
		@DisplayName("두 층 가운데 하나라도 값이 없으면 비어 있다")
		void noValue() {
			assertThat(grid.lookup(37.5, 128.5)).isEmpty();
			assertThat(grid.lookup(37.5, 129.5)).isEmpty();
		}

		@Test
		@DisplayName("격자 밖이면 비어 있다")
		void outside() {
			assertThat(grid.lookup(38.0001, 127.5)).isEmpty();
			assertThat(grid.lookup(36.0, 127.5)).isEmpty();
			assertThat(grid.lookup(37.5, 126.9999)).isEmpty();
			assertThat(grid.lookup(37.5, 130.0)).isEmpty();
			assertThat(grid.lookup(Double.NaN, 127.5)).isEmpty();
		}

		@Test
		@DisplayName("다른 파일, 다른 버전, 다른 층 수, 끊긴 파일은 읽지 않는다")
		void rejectsBadFiles() {
			assertThatThrownBy(() -> grid(file("SKYG", 1, 2, 3, 2, MEDIAN, MAX)))
				.isInstanceOf(IllegalStateException.class).hasMessageContaining("격자 파일이 아닙니다");
			assertThatThrownBy(() -> grid(file("SKYL", 2, 2, 3, 2, MEDIAN, MAX)))
				.isInstanceOf(IllegalStateException.class).hasMessageContaining("버전");
			assertThatThrownBy(() -> grid(file("SKYL", 1, 2, 3, 1, MEDIAN, MAX)))
				.isInstanceOf(IllegalStateException.class).hasMessageContaining("층 수");
			assertThatThrownBy(() -> grid(file("SKYL", 1, 2, 3, 2, MEDIAN, new byte[4])))
				.isInstanceOf(IllegalStateException.class).hasMessageContaining("끊겼습니다");
		}

		private static LightsGrid grid(byte[] gzipped) {
			return new LightsGrid(new ByteArrayInputStream(gzipped), "test");
		}

		private static byte[] file(String magic, int version, int rows, int cols, int layers, byte[] median,
			byte[] max) {
			try {
				ByteArrayOutputStream bytes = new ByteArrayOutputStream();
				try (DataOutputStream out = new DataOutputStream(new GZIPOutputStream(bytes))) {
					out.write(magic.getBytes(StandardCharsets.US_ASCII));
					out.writeInt(version);
					out.writeInt(rows);
					out.writeInt(cols);
					out.writeInt(layers);
					out.writeDouble(38.0);
					out.writeDouble(127.0);
					out.writeDouble(1.0);
					out.writeDouble(-2.005);
					out.writeDouble(0.01);
					out.write(median);
					out.write(max);
				}
				return bytes.toByteArray();
			} catch (IOException e) {
				throw new UncheckedIOException(e);
			}
		}
	}

	/**
	 * 클래스패스의 실제 파일. scripts/lightpollution/export_lights.py로 다시 만들면 값이 바뀐다.
	 * 칸 안 값은 docs/SCORING.md "직접 보이는 불빛"의 검증 때 읽은 값과 같은 칸이다.
	 */
	@Nested
	@DisplayName("실제 격자")
	class Real {

		private static final LightsGrid GRID = new LightsGrid();

		@Test
		@DisplayName("대관령 옛 휴게소는 칸 대부분에서 가려지지만 어떤 자리에서는 불빛이 바로 보인다")
		void daegwallyeong() {
			LightsInView lights = GRID.lookup(37.685416, 128.758621).orElseThrow();

			assertThat(lights.median()).isCloseTo(0.743, within(0.001));
			assertThat(lights.max()).isCloseTo(4.69, within(0.01));
		}

		@Test
		@DisplayName("연천 당포성은 성 안이 가려져 있고, 칸 안 어딘가는 불빛이 바로 보인다")
		void dangposeong() {
			LightsInView lights = GRID.lookup(38.0275, 127.01278).orElseThrow();

			assertThat(lights.median()).isCloseTo(0.0815, within(0.0005));
			assertThat(lights.max()).isCloseTo(5.90, within(0.01));
		}

		@Test
		@DisplayName("서울 낙산공원은 시내 불빛이 바로 보이고, 육백마지기는 거의 보이지 않는다")
		void cityAndMountain() {
			assertThat(GRID.lookup(37.580346, 127.008739).orElseThrow().median()).isGreaterThan(100);
			LightsInView yukbaek = GRID.lookup(37.4087, 128.5104).orElseThrow();
			assertThat(yukbaek.median()).isLessThan(0.05);
			assertThat(yukbaek.max()).isLessThan(0.1);
		}

		@Test
		@DisplayName("바다, 남한 밖의 땅, 격자 밖(독도)은 값이 없다")
		void noValue() {
			assertThat(GRID.lookup(37.0, 130.3)).isEmpty();     // 동해 한가운데
			assertThat(GRID.lookup(37.97, 126.55)).isEmpty();   // 개성
			assertThat(GRID.lookup(34.4, 129.3)).isEmpty();     // 쓰시마
			assertThat(GRID.lookup(37.2416, 131.8667)).isEmpty(); // 독도
		}
	}
}
