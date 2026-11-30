package xyz.ncookie.stargazer.domain.weather.cache;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.function.Function;

import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;

import lombok.extern.slf4j.Slf4j;
import tools.jackson.databind.ObjectMapper;
import xyz.ncookie.stargazer.domain.weather.model.CloudGridForecast;
import xyz.ncookie.stargazer.domain.weather.model.ModelRun;
import xyz.ncookie.stargazer.domain.weather.model.WeatherForecast;

/**
 * 예보와, 예보를 받는 데 필요한 상태(모델 실행 시각, 주 소스 장애 표시)를 Redis에 둔다.
 *
 * 항목마다 만료 시간이 달라서 @Cacheable 대신 직접 읽고 쓴다.
 * 상태를 Redis에 두는 이유는 인스턴스가 여러 대여도 같은 판단을 하게 하기 위해서다.
 *
 * Redis에서 읽은 값은 파싱한 채로 잠깐(LOCAL_TTL) 메모리에도 둔다. 밤 추천 한 번이 명소 120여 곳의 예보를 읽는데,
 * 곳마다 Redis를 네 번 오가고 7일 치 JSON을 새로 파싱하던 것이 응답 시간의 대부분이었다. 이 서버가 쓰는 값은 메모리에도
 * 바로 들어가므로, 메모리 사본이 Redis와 어긋나는 것은 다른 곳에서 Redis를 바꿨을 때뿐이고 길어야 LOCAL_TTL이다.
 * 고른 이유는 docs/decisions.md(2026-12-01)에 있다.
 *
 * Redis가 응답하지 않아도 예보 조회 자체는 실패하지 않아야 하므로, 읽기 실패는 "없음"으로, 쓰기 실패는 무시로 처리한다.
 */
@Slf4j
@Component
public class ForecastCache {

	private static final String PREFIX = "forecast:v1:";
	private static final String PRIMARY_DOWN_KEY = PREFIX + "primary-down";
	private static final String CLOUD_GRID_DOWN_KEY = PREFIX + "cloud-grid-down";

	/** 메모리 사본을 두는 시간. 모델 실행을 다시 확인하는 주기(10분)보다 충분히 짧게 둔다 */
	static final Duration LOCAL_TTL = Duration.ofMinutes(1);

	/** 메모리 사본의 최대 항목 수. 예보 하나가 파싱하면 수십 KB라 수십 MB를 넘지 않게 잡았다 */
	static final long LOCAL_MAX_ENTRIES = 600;

	private final StringRedisTemplate redis;
	private final ObjectMapper objectMapper;

	/** Redis 키별로 파싱한 값. Redis에 없던 것도 Optional.empty()로 기억해 같은 키를 거듭 묻지 않는다 */
	private final Cache<String, Optional<Object>> local = Caffeine.newBuilder()
		.expireAfterWrite(LOCAL_TTL)
		.maximumSize(LOCAL_MAX_ENTRIES)
		.build();

	public ForecastCache(StringRedisTemplate redis, ObjectMapper objectMapper) {
		this.redis = redis;
		this.objectMapper = objectMapper;
	}

	public Optional<WeatherForecast> findForecast(String key) {
		return cached(forecastKey(key), this::deserialize);
	}

	public void putForecast(String key, WeatherForecast forecast, Duration ttl) {
		String json;
		try {
			json = objectMapper.writeValueAsString(forecast);
		} catch (RuntimeException e) {
			log.warn("예보를 직렬화하지 못해 캐시에 넣지 않습니다. key={}", key, e);
			return;
		}
		write(forecastKey(key), json, forecast, ttl);
	}

	/**
	 * 마지막으로 확인한 모델 실행. 최근에 확인한 값인지는 isModelRunFresh로 따로 본다.
	 */
	public Optional<ModelRun> findModelRun(String model) {
		return cached(runKey(model), ForecastCache::parseModelRun);
	}

	public boolean isModelRunFresh(String model) {
		return cached(runFreshKey(model), Optional::of).isPresent();
	}

	/**
	 * @param freshFor 이 시간 동안은 다시 확인하지 않는다
	 * @param keepFor  다시 확인하지 못해도 이 시간 동안은 이 값을 기억한다
	 */
	public void putModelRun(String model, ModelRun run, Duration freshFor, Duration keepFor) {
		String value = run.initialisedAt().getEpochSecond() + ":" + run.updateInterval().toSeconds();
		write(runKey(model), value, run, keepFor);
		write(runFreshKey(model), "1", "1", freshFor);
	}

	/**
	 * 구름 지도용 격자 예보. 모델 실행마다 하나다.
	 */
	public Optional<CloudGridForecast> findCloudGrid(String key) {
		return cached(cloudGridKey(key), json -> {
			try {
				return Optional.of(objectMapper.readValue(json, CloudGridForecast.class));
			} catch (RuntimeException e) {
				log.warn("캐시에 있던 격자 예보를 읽지 못해 버립니다.", e);
				return Optional.empty();
			}
		});
	}

	public void putCloudGrid(String key, CloudGridForecast grid, Duration ttl) {
		String json;
		try {
			json = objectMapper.writeValueAsString(grid);
		} catch (RuntimeException e) {
			log.warn("격자 예보를 직렬화하지 못해 캐시에 넣지 않습니다. key={}", key, e);
			return;
		}
		write(cloudGridKey(key), json, grid, ttl);
	}

	public boolean isCloudGridDown() {
		return cached(CLOUD_GRID_DOWN_KEY, Optional::of).isPresent();
	}

	public void markCloudGridDown(Duration ttl) {
		write(CLOUD_GRID_DOWN_KEY, "1", "1", ttl);
	}

	public boolean isPrimaryDown() {
		return cached(PRIMARY_DOWN_KEY, Optional::of).isPresent();
	}

	public void markPrimaryDown(Duration ttl) {
		write(PRIMARY_DOWN_KEY, "1", "1", ttl);
	}

	/**
	 * 메모리 사본을 모두 버린다. Redis를 밖에서 비운 뒤(테스트) 다음 조회가 Redis를 다시 읽게 할 때 쓴다.
	 */
	public void clearLocal() {
		local.invalidateAll();
	}

	private static String cloudGridKey(String key) {
		return PREFIX + "cloud-grid:" + key;
	}

	private static String forecastKey(String key) {
		return PREFIX + "data:" + key;
	}

	private static String runKey(String model) {
		return PREFIX + "run:" + model;
	}

	private static String runFreshKey(String model) {
		return PREFIX + "run-fresh:" + model;
	}

	private static Optional<ModelRun> parseModelRun(String value) {
		String[] parts = value.split(":");
		if (parts.length != 2) {
			return Optional.empty();
		}
		try {
			return Optional.of(new ModelRun(
				Instant.ofEpochSecond(Long.parseLong(parts[0])),
				Duration.ofSeconds(Long.parseLong(parts[1]))
			));
		} catch (NumberFormatException e) {
			return Optional.empty();
		}
	}

	/**
	 * 메모리 사본이 있으면 그것을, 없으면 Redis에서 읽어 파싱한 값을 사본으로 남기고 돌려준다.
	 */
	@SuppressWarnings("unchecked")
	private <T> Optional<T> cached(String key, Function<String, Optional<T>> parse) {
		Optional<Object> value = local.get(key, missing -> read(missing).flatMap(parse).map(Object.class::cast));
		return (Optional<T>) value;
	}

	private Optional<String> read(String key) {
		try {
			return Optional.ofNullable(redis.opsForValue().get(key));
		} catch (RuntimeException e) {
			log.warn("예보 캐시를 읽지 못했습니다. key={}", key, e);
			return Optional.empty();
		}
	}

	/**
	 * Redis에 쓰고, 파싱한 값을 메모리 사본으로도 둔다. Redis에 쓰지 못해도 사본은 남긴다.
	 */
	private void write(String key, String value, Object parsed, Duration ttl) {
		local.put(key, Optional.of(parsed));
		try {
			redis.opsForValue().set(key, value, ttl);
		} catch (RuntimeException e) {
			log.warn("예보 캐시에 쓰지 못했습니다. key={}", key, e);
		}
	}

	private Optional<WeatherForecast> deserialize(String json) {
		try {
			return Optional.of(objectMapper.readValue(json, WeatherForecast.class));
		} catch (RuntimeException e) {
			log.warn("캐시에 있던 예보를 읽지 못해 버립니다.", e);
			return Optional.empty();
		}
	}
}
