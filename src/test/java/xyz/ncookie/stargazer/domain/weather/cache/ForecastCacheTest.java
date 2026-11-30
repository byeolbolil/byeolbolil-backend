package xyz.ncookie.stargazer.domain.weather.cache;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import tools.jackson.databind.ObjectMapper;
import xyz.ncookie.stargazer.domain.weather.model.ForecastSource;
import xyz.ncookie.stargazer.domain.weather.model.HourlyWeather;
import xyz.ncookie.stargazer.domain.weather.model.WeatherForecast;
import xyz.ncookie.stargazer.support.IntegrationTestSupport;

/**
 * Redis에서 읽은 값을 메모리에 잠깐 두는 동작을 확인한다. Redis는 컨테이너로 띄운 실제 Redis다.
 */
class ForecastCacheTest extends IntegrationTestSupport {

	private static final String KEY = "ecmwf_ifs:1795413600:753:2579";
	private static final String REDIS_KEY = "forecast:v1:data:" + KEY;
	private static final String PRIMARY_DOWN_KEY = "forecast:v1:primary-down";

	@Autowired
	private ForecastCache forecastCache;

	@Autowired
	private ObjectMapper objectMapper;

	@Test
	@DisplayName("Redis에서 읽은 예보는 메모리에 남아, Redis에서 지워져도 사본을 버리기 전까지 그대로 준다")
	void keepsReadForecastInMemory() {
		WeatherForecast forecast = forecast();
		redis.opsForValue().set(REDIS_KEY, objectMapper.writeValueAsString(forecast));

		assertThat(forecastCache.findForecast(KEY)).contains(forecast);

		redis.delete(REDIS_KEY);
		assertThat(forecastCache.findForecast(KEY)).contains(forecast);

		forecastCache.clearLocal();
		assertThat(forecastCache.findForecast(KEY)).isEmpty();
	}

	@Test
	@DisplayName("이 서버가 넣은 값은 Redis를 다시 읽지 않고 바로 준다")
	void writesGoToMemoryToo() {
		forecastCache.markPrimaryDown(Duration.ofMinutes(1));
		redis.delete(PRIMARY_DOWN_KEY);

		assertThat(forecastCache.isPrimaryDown()).isTrue();
	}

	@Test
	@DisplayName("Redis에 없던 값도 없다는 사실을 기억해, 사본을 버리기 전까지는 다시 묻지 않는다")
	void remembersAbsence() {
		assertThat(forecastCache.isPrimaryDown()).isFalse();

		redis.opsForValue().set(PRIMARY_DOWN_KEY, "1");
		assertThat(forecastCache.isPrimaryDown()).isFalse();

		forecastCache.clearLocal();
		assertThat(forecastCache.isPrimaryDown()).isTrue();
	}

	private static WeatherForecast forecast() {
		Instant start = Instant.parse("2026-11-23T18:00:00Z");
		List<HourlyWeather> hours = List.of(
			new HourlyWeather(start, 10, 0, 5, 20, 70, -3.5, 1.2, 24000),
			new HourlyWeather(start.plusSeconds(3600), 15, 5, 5, 30, 75, -3.8, 0.9, null)
		);
		return new WeatherForecast(ForecastSource.OPEN_METEO, Instant.parse("2026-11-23T06:00:00Z"), 37.625, 128.95, hours);
	}
}
