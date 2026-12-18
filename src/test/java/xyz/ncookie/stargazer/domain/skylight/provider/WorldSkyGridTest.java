package xyz.ncookie.stargazer.domain.skylight.provider;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import java.nio.charset.StandardCharsets;
import java.time.Duration;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.ExpectedCount;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestTemplate;

import io.github.bucket4j.Bandwidth;
import io.github.bucket4j.Bucket;
import xyz.ncookie.stargazer.domain.skylight.exception.SkyLightErrorCode;
import xyz.ncookie.stargazer.domain.skylight.exception.SkyLightException;
import xyz.ncookie.stargazer.domain.skylight.model.SkyLight;
import xyz.ncookie.stargazer.support.SkyGridFiles;

class WorldSkyGridTest {

	private static final String BASE = "https://tiles.example.com/sky/test";

	@Nested
	@DisplayName("조각 이름")
	class ChunkName {

		@ParameterizedTest(name = "({0}, {1}) -> {2}")
		@CsvSource({
			"37.5, 127.0, N40E120",
			// 남쪽과 서쪽 경계는 그 조각에 든다
			"30.0, 120.0, N40E120",
			"40.0, 130.0, N50E130",
			"0.0, 0.0, N10E000",
			"-0.5, -0.5, N00W010",
			"-10.0, 0.0, N00E000",
			"-15.0, 5.0, S10E000",
			"-35.0, -135.0, S30W140",
			"75.0, -180.0, N80W180",
			// 경도 180도는 -180도와 같은 자리다
			"79.99, 180.0, N80W180",
			"-70.0, 179.9, S60E170",
		})
		void named(double latitude, double longitude, String expected) {
			assertThat(WorldSkyGrid.chunkName(latitude, longitude)).contains(expected);
		}

		@ParameterizedTest(name = "({0}, {1})")
		@CsvSource({"80.0, 0.0", "89.9, 10.0", "-70.01, 0.0", "-90.0, 0.0"})
		@DisplayName("조각이 없는 위도면 이름이 없다")
		void outsideRange(double latitude, double longitude) {
			assertThat(WorldSkyGrid.chunkName(latitude, longitude)).isEmpty();
		}
	}

	@Nested
	@DisplayName("읽기")
	class Lookup {

		private final RestTemplate restTemplate = new RestTemplate();
		private final MockRestServiceServer server = MockRestServiceServer.bindTo(restTemplate).build();
		private final WorldSkyGrid grid = new WorldSkyGrid(restTemplate, BASE + "/", bucket(30));

		@Test
		@DisplayName("네 격자점 사이를 로그값으로 보간한다")
		void interpolates() {
			// 2 x 2 격자. 격자점은 위도 37.5와 32.5, 경도 122.5와 127.5에 있다
			expect("N40E120", SkyGridFiles.of(40, 120, 5, 2, 2,
				new short[] {0, 1000, 2000, 3000}, new short[] {-1000, -1000, 1000, 1000}));

			SkyLight sky = grid.lookup(35.0, 125.0).orElseThrow();

			assertThat(sky.skyBrightness()).isCloseTo(Math.pow(10, 1.5), within(1e-9));
			assertThat(sky.nearbyRadiance()).isCloseTo(1.0, within(1e-9));
			server.verify();
		}

		@Test
		@DisplayName("조각 가장자리의 반 칸 안은 이웃 조각을 받지 않고 가장자리 격자점으로 당겨 읽는다")
		void clampsAtEdges() {
			expect("N40E120", SkyGridFiles.of(40, 120, 5, 2, 2,
				new short[] {0, 1000, 2000, 3000}, new short[] {0, 0, 0, 0}));

			// 북서쪽 모서리 가까이는 첫 격자점, 남동쪽 모서리 가까이는 마지막 격자점의 값이다
			assertThat(grid.lookup(39.9, 120.1).orElseThrow().skyBrightness()).isCloseTo(1.0, within(1e-9));
			assertThat(grid.lookup(30.0, 129.99).orElseThrow().skyBrightness()).isCloseTo(1000.0, within(1e-6));
			server.verify();
		}

		@Test
		@DisplayName("gzip을 풀어 보낸 본문도 읽는다")
		void readsPlainBody() {
			byte[] plain = SkyGridFiles.plain(40, 120, 5, 2, 2, new short[] {500, 500, 500, 500},
				new short[] {0, 0, 0, 0});
			expect("N40E120", plain);

			assertThat(grid.lookup(35.0, 125.0).orElseThrow().skyBrightness())
				.isCloseTo(Math.pow(10, 0.5), within(1e-9));
		}

		@Test
		@DisplayName("메모리의 조각은 다시 받지 않는다")
		void cachesChunk() {
			expect("N40E120", uniform(40, 120));

			grid.lookup(35.0, 125.0);
			grid.lookup(37.0, 127.0);

			server.verify();
		}

		@Test
		@DisplayName("조각을 셋까지만 두고, 가장 오래 읽지 않은 조각을 버렸다가 다시 받는다")
		void evictsLeastRecentlyUsed() {
			RestTemplate restTemplate = new RestTemplate();
			MockRestServiceServer unordered = MockRestServiceServer.bindTo(restTemplate).ignoreExpectOrder(true).build();
			WorldSkyGrid grid = new WorldSkyGrid(restTemplate, BASE, bucket(30));
			stub(unordered, "N40E120", ExpectedCount.once(), uniform(40, 120));
			stub(unordered, "N40E130", ExpectedCount.times(2), uniform(40, 130));
			stub(unordered, "N50E120", ExpectedCount.once(), uniform(50, 120));
			stub(unordered, "N50E130", ExpectedCount.once(), uniform(50, 130));

			grid.lookup(35, 125);   // N40E120
			grid.lookup(35, 135);   // N40E130
			grid.lookup(35, 125);   // N40E120을 다시 읽어서 N40E130이 가장 오래 읽지 않은 조각이 된다
			grid.lookup(45, 125);   // N50E120. 셋이 찼다
			grid.lookup(45, 135);   // N50E130. N40E130을 버린다
			grid.lookup(35, 125);   // 아직 있다
			grid.lookup(45, 125);   // 아직 있다
			grid.lookup(35, 135);   // 버린 N40E130은 다시 받는다

			unordered.verify();
		}

		@Test
		@DisplayName("저장소에 없는 조각이면 비어 있다")
		void missingChunk() {
			server.expect(requestTo(BASE + "/S30W140.bin.gz"))
				.andExpect(method(HttpMethod.GET))
				.andRespond(withStatus(HttpStatus.NOT_FOUND));

			assertThat(grid.lookup(-35.0, -135.0)).isEmpty();
			server.verify();
		}

		@Test
		@DisplayName("조각이 없는 위도면 받으러 가지 않고 비어 있다")
		void outsideRangeMakesNoCall() {
			assertThat(grid.lookup(85.0, 20.0)).isEmpty();
			assertThat(grid.lookup(-75.0, 20.0)).isEmpty();
			server.verify();
		}

		@Test
		@DisplayName("서버 오류는 503 예외이고, 실패를 기억하지 않아 다음 요청이 다시 받는다")
		void serverErrorIsNotCached() {
			server.expect(requestTo(BASE + "/N40E120.bin.gz")).andRespond(withServerError());
			expect("N40E120", uniform(40, 120));

			assertThatThrownBy(() -> grid.lookup(35.0, 125.0))
				.isInstanceOf(SkyLightException.class)
				.extracting(e -> ((SkyLightException) e).getErrorCode())
				.isEqualTo(SkyLightErrorCode.SKY_DATA_UNAVAILABLE);
			assertThat(grid.lookup(35.0, 125.0)).isPresent();
			server.verify();
		}

		@Test
		@DisplayName("격자 파일이 아니면 503 예외다")
		void badFile() {
			expect("N40E120", "<html>not found</html>".getBytes(StandardCharsets.UTF_8));

			assertThatThrownBy(() -> grid.lookup(35.0, 125.0))
				.isInstanceOf(SkyLightException.class)
				.extracting(e -> ((SkyLightException) e).getErrorCode())
				.isEqualTo(SkyLightErrorCode.SKY_DATA_UNAVAILABLE);
		}

		@Test
		@DisplayName("내려받기 상한에 걸리면 받지 않고 503 예외다. 메모리의 조각은 그래도 읽는다")
		void downloadCap() {
			WorldSkyGrid capped = new WorldSkyGrid(restTemplate, BASE, bucket(1));
			expect("N40E120", uniform(40, 120));

			assertThat(capped.lookup(35.0, 125.0)).isPresent();
			assertThatThrownBy(() -> capped.lookup(45.0, 125.0))
				.isInstanceOf(SkyLightException.class)
				.extracting(e -> ((SkyLightException) e).getErrorCode())
				.isEqualTo(SkyLightErrorCode.SKY_DATA_UNAVAILABLE);
			assertThat(capped.lookup(36.0, 126.0)).isPresent();
			server.verify();
		}

		private void expect(String name, byte[] body) {
			stub(server, name, ExpectedCount.once(), body);
		}
	}

	private static void stub(MockRestServiceServer server, String name, ExpectedCount count, byte[] body) {
		server.expect(count, requestTo(BASE + "/" + name + ".bin.gz"))
			.andExpect(method(HttpMethod.GET))
			.andRespond(withSuccess(body, MediaType.APPLICATION_OCTET_STREAM));
	}

	/** 조각 하나를 덮는 2 x 2 격자 */
	private static byte[] uniform(double north, double west) {
		return SkyGridFiles.uniform(north, west, 5, 2, 2, (short) 500, (short) 0);
	}

	private static Bucket bucket(int perMinute) {
		return Bucket.builder()
			.addLimit(Bandwidth.builder().capacity(perMinute).refillGreedy(perMinute, Duration.ofMinutes(1)).build())
			.build();
	}
}
