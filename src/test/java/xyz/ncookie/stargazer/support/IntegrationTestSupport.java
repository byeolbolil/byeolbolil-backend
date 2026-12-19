package xyz.ncookie.stargazer.support;

import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.data.redis.core.RedisCallback;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

import io.github.bucket4j.Bucket;
import xyz.ncookie.stargazer.domain.feedback.domain.FeedbackRateLimiter;
import xyz.ncookie.stargazer.domain.skylight.provider.WorldSkyGrid;
import xyz.ncookie.stargazer.domain.weather.cache.ForecastCache;
import xyz.ncookie.stargazer.mcp.McpRateLimiter;

/**
 * 통합 테스트의 공통 기반.
 *
 * 애플리케이션 전체를 띄우되 MySQL과 Redis는 Testcontainers로, 외부 API는 ExternalApiStubs로 바꾼다.
 * 이 클래스를 상속한 테스트는 같은 컨텍스트 설정을 쓰므로 컨텍스트와 컨테이너를 공유한다.
 * 설정이 다른 컨텍스트가 필요해지면 컨테이너가 한 벌 더 뜬다는 점을 감안해야 한다.
 * 보통은 MockMvc로 부르지만 실제 포트도 연다. MockMvc는 Tomcat의 파라미터 해석과 /error 재전달을 거치지 않으므로,
 * 그 경로를 봐야 하는 테스트는 {@link #port}로 실제 HTTP 요청을 보낸다.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
@AutoConfigureMockMvc
@Import({TestContainersConfig.class, ExternalApiStubConfig.class, TestClockConfig.class, FakeMediaStorageConfig.class})
public abstract class IntegrationTestSupport {

	@Autowired
	protected MockMvcTester mvc;

	@LocalServerPort
	protected int port;

	@Autowired
	protected ExternalApiStubs externalApi;

	@Autowired
	protected StringRedisTemplate redis;

	@Autowired
	protected TestClock clock;

	@Autowired
	protected FakeMediaStorage mediaStorage;

	@Autowired
	private ForecastCache forecastCache;

	@Autowired
	private Bucket photonRateLimitBucket;

	@Autowired
	private Bucket kakaoRateLimitBucket;

	@Autowired
	private Bucket skyChunkDownloadBucket;

	@Autowired
	private WorldSkyGrid worldSkyGrid;

	@Autowired
	private McpRateLimiter mcpRateLimiter;

	@Autowired
	private FeedbackRateLimiter feedbackRateLimiter;

	/**
	 * 컨텍스트를 공유하므로 테스트 사이에 남는 상태를 매번 비운다.
	 * Redis의 모든 키(예보, 지명 검색 캐시와 로그인 토큰)와 예보의 메모리 사본, Photon, 카카오 호출 제한 토큰, 세계 하늘 밝기 조각과 그 내려받기 상한, /mcp 호출 상한, 피드백 상한, 외부 API 대체 응답, 고정해 둔 시각, 가짜 사진 저장소가 대상이다.
	 */
	@BeforeEach
	void resetSharedState() {
		flushRedis();
		photonRateLimitBucket.reset();
		kakaoRateLimitBucket.reset();
		skyChunkDownloadBucket.reset();
		worldSkyGrid.clearCache();
		mcpRateLimiter.reset();
		feedbackRateLimiter.reset();
		externalApi.reset();
		clock.reset();
		mediaStorage.reset();
	}

	/**
	 * Redis를 비우고 예보의 메모리 사본도 버린다. 예보는 모델 실행 시각으로 캐시되므로, 한 테스트 안에서 다른 날씨를 주려면
	 * 둘 다 비워야 한다.
	 */
	protected void flushRedis() {
		redis.execute((RedisCallback<Void>) connection -> {
			connection.serverCommands().flushDb();
			return null;
		});
		forecastCache.clearLocal();
	}
}
