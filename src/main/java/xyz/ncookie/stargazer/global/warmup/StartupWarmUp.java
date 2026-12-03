package xyz.ncookie.stargazer.global.warmup;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.boot.web.server.WebServer;
import org.springframework.boot.web.server.context.WebServerApplicationContext;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import lombok.extern.slf4j.Slf4j;

/**
 * 서버가 뜬 직후 밤 추천을 한 번씩 스스로 불러 둔다.
 *
 * 새로 뜬 JVM은 밤 추천 경로의 클래스를 아직 읽지 않았고 JIT도 돌지 않아서, 배포 뒤 첫 요청이 10초 넘게 걸렸다.
 * 예보는 Redis에 남아 있으므로 그 시간은 거의 다 JVM이 처음 도는 값이다. 잰 값과 고른 이유는
 * docs/decisions.md(2026-12-03, 배포 뒤 첫 요청)에 있다.
 *
 * 서비스 메서드 대신 HTTP로 부르는 것은 보안 필터, 요청 바인딩, 응답 직렬화까지 함께 데우려는 것이다.
 * 준비 완료를 늦추지 않게 별도 스레드에서 돌고, 실패해도 로그만 남긴다. 예보가 캐시에 없으면 사용자 요청과 똑같이
 * 받아 오므로, 예보 미리 받기(ForecastWarmingScheduler)가 받는 것 밖의 외부 호출은 없다.
 * warm-up.enabled를 false로 두면 돌지 않는다. 테스트 프로필이 그렇게 둔다.
 */
@Slf4j
@Component
@ConditionalOnProperty(name = "warm-up.enabled", havingValue = "true", matchIfMissing = true)
public class StartupWarmUp {

	/** 첫 화면이 여는 두 요청. 로그인하지 않은 기본값으로 부른다 */
	static final List<String> PATHS = List.of(
		"/api/v1/recommendations/tonight",
		"/api/v1/recommendations/nights"
	);

	// 정책: 캐시가 비어 예보를 모두 받아야 하는 경우까지 기다릴 시간. 사용자 요청에는 상관없다
	private static final Duration REQUEST_TIMEOUT = Duration.ofMinutes(3);

	@EventListener(ApplicationReadyEvent.class)
	public void onReady(ApplicationReadyEvent event) {
		if (!(event.getApplicationContext() instanceof WebServerApplicationContext context)) {
			return;
		}
		WebServer webServer = context.getWebServer();
		if (webServer == null || webServer.getPort() <= 0) {
			return;
		}
		String baseUrl = "http://127.0.0.1:" + webServer.getPort();
		Thread thread = new Thread(() -> warm(baseUrl), "startup-warm-up");
		thread.setDaemon(true);
		thread.start();
	}

	/**
	 * 경로마다 GET을 한 번 보낸다. 예외를 밖으로 던지지 않는다.
	 *
	 * @return 경로마다 받은 상태 코드. 응답을 받지 못했으면 -1
	 */
	List<Integer> warm(String baseUrl) {
		List<Integer> statuses = new ArrayList<>();
		long started = System.nanoTime();
		HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
		for (String path : PATHS) {
			statuses.add(get(client, baseUrl + path));
		}
		log.info("밤 추천을 미리 한 번 불러 두었습니다. status={}, {}ms",
			statuses, Duration.ofNanos(System.nanoTime() - started).toMillis());
		return statuses;
	}

	private int get(HttpClient client, String url) {
		try {
			HttpRequest request = HttpRequest.newBuilder(URI.create(url)).timeout(REQUEST_TIMEOUT).GET().build();
			return client.send(request, HttpResponse.BodyHandlers.discarding()).statusCode();
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			return -1;
		} catch (Exception e) {
			// 미리 불러 두기는 덤이다. 실패하면 첫 사용자가 지금처럼 조금 기다릴 뿐이다
			log.warn("밤 추천을 미리 불러 두지 못했습니다. url={}, {}", url, e.toString());
			return -1;
		}
	}
}
