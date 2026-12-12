package xyz.ncookie.stargazer.mcp;

import java.time.Duration;
import java.util.OptionalLong;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.github.benmanes.caffeine.cache.Ticker;

import io.github.bucket4j.Bandwidth;
import io.github.bucket4j.Bucket;
import io.github.bucket4j.ConsumptionProbe;
import io.github.bucket4j.TimeMeter;

/**
 * /mcp 호출의 상한. 주소마다 한 통, 모두가 함께 쓰는 한 통이 있다. 사람보다 훨씬 자주 부르는 에이전트가 한 곳에서 몰아 부르는 것과,
 * 여럿이 함께 Open-Meteo의 무료 한도를 다 쓰는 것을 함께 막는다.
 *
 * 주소별 통은 한동안 부르지 않으면 버리고 수에도 상한을 둬서, 주소가 많이 바뀌어도 메모리가 끝없이 늘지 않는다.
 */
@Component
public class McpRateLimiter {

	private static final Duration PERIOD = Duration.ofMinutes(1);

	// 한 통이 다 차는 데 1분이 걸리므로, 10분 동안 부르지 않은 주소의 통은 가득 찬 새 통과 같다
	private static final Duration IDLE_EXPIRY = Duration.ofMinutes(10);

	private final McpRateLimitProperties properties;
	private final TimeMeter timeMeter;
	private final Cache<String, Bucket> clients;
	private final Bucket global;

	@Autowired
	public McpRateLimiter(McpRateLimitProperties properties) {
		this(properties, TimeMeter.SYSTEM_NANOTIME, Ticker.systemTicker());
	}

	McpRateLimiter(McpRateLimitProperties properties, TimeMeter timeMeter, Ticker ticker) {
		this.properties = properties;
		this.timeMeter = timeMeter;
		this.clients = Caffeine.newBuilder()
			.expireAfterAccess(IDLE_EXPIRY)
			.maximumSize(properties.maxClients())
			.ticker(ticker)
			.build();
		this.global = bucket(properties.globalPerMinute());
	}

	/**
	 * 한 번 부를 몫을 쓴다. 주소의 통을 먼저 보고, 그 주소가 넘치지 않았을 때만 함께 쓰는 통을 쓴다.
	 *
	 * @return 쓸 수 있으면 비어 있고, 넘쳤으면 다시 부를 수 있을 때까지의 초
	 */
	public OptionalLong tryAcquire(String client) {
		ConsumptionProbe perClient = clients.get(client, key -> bucket(properties.perClientPerMinute()))
			.tryConsumeAndReturnRemaining(1);
		if (!perClient.isConsumed()) {
			return OptionalLong.of(secondsOf(perClient));
		}
		ConsumptionProbe overall = global.tryConsumeAndReturnRemaining(1);
		if (!overall.isConsumed()) {
			return OptionalLong.of(secondsOf(overall));
		}
		return OptionalLong.empty();
	}

	/** 기억하는 주소 수. 테스트가 상한을 확인할 때 쓴다 */
	long trackedClients() {
		clients.cleanUp();
		return clients.estimatedSize();
	}

	/** 모든 통을 새로 채운다. 통합 테스트가 테스트 사이에 부른다 */
	public void reset() {
		clients.invalidateAll();
		global.reset();
	}

	private Bucket bucket(int perMinute) {
		return Bucket.builder()
			.addLimit(Bandwidth.builder().capacity(perMinute).refillGreedy(perMinute, PERIOD).build())
			.withCustomTimePrecision(timeMeter)
			.build();
	}

	private static long secondsOf(ConsumptionProbe probe) {
		return Math.max(1, Duration.ofNanos(probe.getNanosToWaitForRefill()).toSeconds() + 1);
	}
}
