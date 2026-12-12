package xyz.ncookie.stargazer.mcp;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.util.OptionalLong;
import java.util.concurrent.atomic.AtomicLong;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

import io.github.bucket4j.TimeMeter;

class McpRateLimiterTest {

	/** Bucket4j의 통과 Caffeine 캐시가 함께 읽는 가짜 시계 */
	private final AtomicLong nanos = new AtomicLong();

	private final TimeMeter timeMeter = new TimeMeter() {
		@Override
		public long currentTimeNanos() {
			return nanos.get();
		}

		@Override
		public boolean isWallClockBased() {
			return false;
		}
	};

	private McpRateLimiter limiter(int perClient, int global, int maxClients) {
		return new McpRateLimiter(new McpRateLimitProperties(perClient, global, maxClients), timeMeter, nanos::get);
	}

	private void advance(Duration duration) {
		nanos.addAndGet(duration.toNanos());
	}

	@Test
	@DisplayName("한 주소는 1분에 정한 수까지 부르고, 넘치면 기다릴 초를 받는다")
	void perClient() {
		McpRateLimiter limiter = limiter(3, 100, 10);

		for (int i = 0; i < 3; i++) {
			assertThat(limiter.tryAcquire("1.1.1.1")).isEmpty();
		}
		OptionalLong retryAfter = limiter.tryAcquire("1.1.1.1");
		assertThat(retryAfter).isPresent();
		assertThat(retryAfter.getAsLong()).isBetween(1L, 21L);

		// 다른 주소는 따로 센다
		assertThat(limiter.tryAcquire("2.2.2.2")).isEmpty();

		// 20초가 지나면 한 번 몫이 다시 찬다(1분에 3번)
		advance(Duration.ofSeconds(20));
		assertThat(limiter.tryAcquire("1.1.1.1")).isEmpty();
		assertThat(limiter.tryAcquire("1.1.1.1")).isPresent();
	}

	@Test
	@DisplayName("모든 주소를 합친 상한을 넘으면 처음 오는 주소도 막는다")
	void global() {
		McpRateLimiter limiter = limiter(10, 2, 10);

		assertThat(limiter.tryAcquire("1.1.1.1")).isEmpty();
		assertThat(limiter.tryAcquire("2.2.2.2")).isEmpty();
		assertThat(limiter.tryAcquire("3.3.3.3")).isPresent();

		advance(Duration.ofSeconds(30));
		assertThat(limiter.tryAcquire("3.3.3.3")).isEmpty();
	}

	@Test
	@DisplayName("주소별 통은 상한 수를 넘겨 기억하지 않고, 한동안 부르지 않으면 버린다")
	void boundedClients() {
		McpRateLimiter limiter = limiter(5, 1000, 3);

		for (int i = 0; i < 50; i++) {
			limiter.tryAcquire("10.0.0." + i);
		}
		assertThat(limiter.trackedClients()).isLessThanOrEqualTo(3);

		advance(Duration.ofMinutes(11));
		assertThat(limiter.trackedClients()).isZero();
	}

	@Test
	@DisplayName("Caddy를 거친 연결은 X-Forwarded-For의 맨 끝 값을, 그 밖에는 연결 주소를 쓴다")
	void clientAddress() {
		assertThat(ClientAddress.of(request("172.18.0.3", "203.0.113.7"))).isEqualTo("203.0.113.7");
		// 상대가 앞에 꾸며 넣은 값은 쓰지 않는다
		assertThat(ClientAddress.of(request("172.18.0.3", "1.2.3.4, 203.0.113.7"))).isEqualTo("203.0.113.7");
		// Caddy를 거치지 않은 연결의 헤더는 믿지 않는다
		assertThat(ClientAddress.of(request("198.51.100.9", "1.2.3.4"))).isEqualTo("198.51.100.9");
		assertThat(ClientAddress.of(request("172.18.0.3", null))).isEqualTo("172.18.0.3");
	}

	private static MockHttpServletRequest request(String remote, String forwardedFor) {
		MockHttpServletRequest request = new MockHttpServletRequest("POST", "/mcp");
		request.setRemoteAddr(remote);
		if (forwardedFor != null) {
			request.addHeader("X-Forwarded-For", forwardedFor);
		}
		return request;
	}
}
