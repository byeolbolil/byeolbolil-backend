package xyz.ncookie.stargazer.global.config;

import java.time.Duration;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import io.github.bucket4j.Bandwidth;
import io.github.bucket4j.Bucket;

/**
 * 세계 하늘 밝기 조각을 내려받는 횟수의 상한. 메모리에 둔 조각을 읽을 때는 토큰을 쓰지 않는다.
 *
 * 근거 자료가 없는 운영상의 값이다. 누가 지도에서 세계 곳곳을 눌러 대도 서버가 조각을 끝없이 받아 오고 풀어 읽느라
 * 대역폭과 CPU를 쓰지 않게 막는다(docs/decisions.md 2026-12-19 "세계 하늘 밝기").
 */
@Configuration
public class SkyChunkRateLimitConfig {

	public static final int PER_MINUTE = 30;

	@Bean
	public Bucket skyChunkDownloadBucket() {
		Bandwidth limit = Bandwidth.builder()
			.capacity(PER_MINUTE)
			.refillGreedy(PER_MINUTE, Duration.ofMinutes(1))
			.build();
		return Bucket.builder()
			.addLimit(limit)
			.build();
	}
}
