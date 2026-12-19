package xyz.ncookie.stargazer.domain.feedback.domain;

import java.time.Duration;

import org.springframework.stereotype.Component;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;

import io.github.bucket4j.Bandwidth;
import io.github.bucket4j.Bucket;

/**
 * 로그인 없이 받는 일반 피드백의 상한. 주소마다 한 통, 모두가 함께 쓰는 한 통이 있다(McpRateLimiter와 같은 모양).
 * 한 곳에서 몰아 보내는 것과, 주소를 바꿔 가며 표를 채우는 것을 함께 막는다.
 *
 * 값은 모두 정책이다(docs/decisions.md 2026-12-20 "밤 계획과 피드백"). 사람이 한 시간에 의견을 다섯 번 넘게 보낼 일은
 * 드물고, 서비스 전체로 한 시간에 60건이면 지금 이용자 수로는 넉넉하다.
 */
@Component
public class FeedbackRateLimiter {

	private static final Duration PERIOD = Duration.ofHours(1);
	static final int PER_CLIENT_PER_HOUR = 5;
	static final int GLOBAL_PER_HOUR = 60;
	private static final int MAX_CLIENTS = 10_000;

	private final Cache<String, Bucket> clients = Caffeine.newBuilder()
		.expireAfterAccess(PERIOD)
		.maximumSize(MAX_CLIENTS)
		.build();
	private final Bucket global = bucket(GLOBAL_PER_HOUR);

	/** 한 건을 보낼 몫을 쓴다. 주소의 통을 먼저 보고, 넘치지 않았을 때만 함께 쓰는 통을 쓴다 */
	public boolean tryAcquire(String client) {
		Bucket perClient = clients.get(client, key -> bucket(PER_CLIENT_PER_HOUR));
		return perClient.tryConsume(1) && global.tryConsume(1);
	}

	/** 모든 통을 새로 채운다. 통합 테스트가 테스트 사이에 부른다 */
	public void reset() {
		clients.invalidateAll();
		global.reset();
	}

	private static Bucket bucket(int perHour) {
		return Bucket.builder()
			.addLimit(Bandwidth.builder().capacity(perHour).refillGreedy(perHour, PERIOD).build())
			.build();
	}
}
