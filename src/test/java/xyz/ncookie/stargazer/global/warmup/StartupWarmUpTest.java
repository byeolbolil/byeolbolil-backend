package xyz.ncookie.stargazer.global.warmup;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import com.sun.net.httpserver.HttpServer;

class StartupWarmUpTest {

	private HttpServer server;

	@AfterEach
	void stop() {
		if (server != null) {
			server.stop(0);
		}
	}

	@Test
	void 첫_화면의_두_요청을_차례로_보낸다() throws IOException {
		List<String> received = new CopyOnWriteArrayList<>();
		server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
		server.createContext("/", exchange -> {
			received.add(exchange.getRequestMethod() + " " + exchange.getRequestURI().getPath());
			int status = exchange.getRequestURI().getPath().endsWith("/nights") ? 503 : 200;
			exchange.sendResponseHeaders(status, -1);
			exchange.close();
		});
		server.start();

		List<Integer> statuses = new StartupWarmUp().warm("http://127.0.0.1:" + server.getAddress().getPort());

		assertThat(received).containsExactly(
			"GET /api/v1/recommendations/tonight",
			"GET /api/v1/recommendations/nights");
		// 실패한 응답이 있어도 나머지를 계속 부르고 상태만 돌려준다
		assertThat(statuses).containsExactly(200, 503);
	}

	@Test
	void 서버에_닿지_않아도_예외를_던지지_않는다() throws IOException {
		server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
		int closedPort = server.getAddress().getPort();
		server.stop(0);
		server = null;

		List<Integer> statuses = new StartupWarmUp().warm("http://127.0.0.1:" + closedPort);

		assertThat(statuses).containsExactly(-1, -1);
	}
}
