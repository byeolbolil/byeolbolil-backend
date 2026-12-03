package xyz.ncookie.stargazer.domain.recommend.application;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import com.jayway.jsonpath.JsonPath;

import xyz.ncookie.stargazer.domain.spot.domain.ObservationSpotDomainService;
import xyz.ncookie.stargazer.domain.spot.entity.ObservationSpot;
import xyz.ncookie.stargazer.domain.weather.domain.WeatherDomainService;
import xyz.ncookie.stargazer.domain.weather.model.ForecastCell;
import xyz.ncookie.stargazer.support.IntegrationTestSupport;

/**
 * 새 모델 실행의 예보를 기본 후보 명소마다 미리 받아 두면, 그 뒤의 밤 추천은 외부로 나가지 않는다.
 * 외부 응답은 2026-11-23 18:49(UTC)에 받아 둔 것이고 모든 칸이 같은 예보를 받는다. 실행 시각은 1795413600이다.
 */
class ForecastWarmingTest extends IntegrationTestSupport {

	private static final String FORECAST = "forecast-ecmwf-ifs-anbandegi-20261123.json";
	private static final String MODEL_META = "meta-ecmwf-ifs-20261123.json";
	private static final String RUN_KEY_PREFIX = "forecast:v1:data:ecmwf_ifs:1795413600:";

	@Autowired
	private ObservationSpotDomainService observationSpotDomainService;

	@Autowired
	private WeatherDomainService weatherDomainService;

	// 받아 둔 실행을 메모리에 기억하므로 공유 컨텍스트의 빈 대신 테스트마다 새로 만든다
	private ForecastWarmingApplicationService service;

	private Set<ForecastCell> cells;

	@BeforeEach
	void setUp() {
		clock.setTo(Instant.parse("2026-11-23T18:50:00Z"));
		service = new ForecastWarmingApplicationService(observationSpotDomainService, weatherDomainService);
		List<ObservationSpot> spots = observationSpotDomainService.findRecommendable();
		cells = spots.stream()
			.map(spot -> ForecastCell.of(spot.getLatitude(), spot.getLongitude()))
			.collect(Collectors.toSet());
	}

	@Test
	@DisplayName("기본 후보 명소의 칸마다 예보를 받아 사용자 요청과 같은 키로 넣는다")
	void warmsEveryCandidateCell() {
		externalApi.openMeteoModelMetaReturns(MODEL_META);
		externalApi.openMeteoForecastReturns(FORECAST);

		assertThat(service.warmDefaultSpots()).isEqualTo(cells.size());

		for (ForecastCell cell : cells) {
			waitForKey(RUN_KEY_PREFIX + cell.key());
		}
	}

	@Test
	@DisplayName("미리 받아 두면 밤 추천은 외부를 부르지 않고 모든 후보를 평가한다")
	void tonightServedWithoutExternalCalls() throws Exception {
		externalApi.openMeteoModelMetaReturns(MODEL_META);
		externalApi.openMeteoForecastReturns(FORECAST);
		service.warmDefaultSpots();

		// 대체 응답을 모두 지운다. 이제 외부 호출이 나가면 실패한다
		externalApi.reset();
		var result = mvc.get().uri("/api/v1/recommendations/tonight").exchange();

		assertThat(result).hasStatusOk();
		String body = result.getResponse().getContentAsString(StandardCharsets.UTF_8);
		int candidateCount = JsonPath.read(body, "$.data.candidateCount");
		int evaluatedCount = JsonPath.read(body, "$.data.evaluatedCount");
		assertThat(candidateCount).isPositive();
		assertThat(evaluatedCount).isEqualTo(candidateCount);
	}

	@Test
	@DisplayName("같은 실행을 다시 확인하면 외부로 나가지 않는다")
	void sameRunIsNotFetchedAgain() {
		externalApi.openMeteoModelMetaReturns(MODEL_META);
		externalApi.openMeteoForecastReturns(FORECAST);
		service.warmDefaultSpots();

		externalApi.reset();
		assertThat(service.warmDefaultSpots()).isZero();
	}

	@Test
	@DisplayName("Open-Meteo가 실패하면 첫 칸에서 멈추고 MET Norway는 부르지 않으며, 다음 확인 때 다시 한다")
	void failureStopsWithoutFallback() {
		// MET Norway는 대체해 두지 않았다. 부르면 AssertionError로 실패한다
		externalApi.openMeteoModelMetaReturns(MODEL_META);
		externalApi.openMeteoForecastFails();

		assertThat(service.warmDefaultSpots()).isEqualTo(1);
		assertThat(redis.hasKey("forecast:v1:primary-down")).isTrue();

		// 1분의 실패 표시가 지난 것처럼 비우고, 주 소스가 돌아온 뒤 다시 확인한다
		flushRedis();
		externalApi.reset();
		externalApi.openMeteoModelMetaReturns(MODEL_META);
		externalApi.openMeteoForecastReturns(FORECAST);

		assertThat(service.warmDefaultSpots()).isEqualTo(cells.size());
	}

	/** Redis 쓰기는 비동기라 키가 생길 때까지 잠깐 기다린다 */
	private void waitForKey(String key) {
		long deadline = System.nanoTime() + Duration.ofSeconds(5).toNanos();
		while (!Boolean.TRUE.equals(redis.hasKey(key))) {
			if (System.nanoTime() > deadline) {
				throw new AssertionError("Redis에 키가 생기지 않았습니다: " + key);
			}
			Thread.onSpinWait();
		}
	}
}
