package xyz.ncookie.stargazer.global.exception;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import xyz.ncookie.stargazer.support.IntegrationTestSupport;

/**
 * 필터나 Tomcat에서 난 오류의 상태 코드를 실제 포트로 본다. MockMvc는 Tomcat의 파라미터 해석도, /error 재전달도 거치지
 * 않아서 이 경로를 재현하지 못한다. 고치기 전에는 아래 요청이 모두 401 "인증이 필요합니다."였다.
 */
class ContainerErrorStatusTest extends IntegrationTestSupport {

	private static final String BAD_PARAMETER_MESSAGE =
		"요청 파라미터를 읽을 수 없습니다. 값은 UTF-8로 퍼센트 인코딩해야 합니다.";

	private final HttpClient http = HttpClient.newHttpClient();

	@Autowired
	private ObjectMapper objectMapper;

	@Test
	@DisplayName("공개 API의 쿼리가 UTF-8이 아니면 400이다")
	void malformedQueryOnPublicApi() throws Exception {
		Reply reply = get("/api/v1/geocode/search?q=%BF%C0");

		assertBadParameter(reply);
	}

	@Test
	@DisplayName("API가 읽지 않는 이름이라도 쿼리가 UTF-8이 아니면 400이다")
	void malformedUnusedQuery() throws Exception {
		Reply reply = get("/api/v1/recommendations/sky?lat=37&lon=127&x=%BF%C0");

		assertBadParameter(reply);
	}

	@Test
	@DisplayName("UTF-8로 인코딩한 한글 쿼리는 그대로 통과한다")
	void wellFormedQueryPasses() throws Exception {
		Reply reply = get("/api/v1/recommendations/sky?lat=37&lon=127&x=%EB%B3%84");

		assertThat(reply.status()).isEqualTo(200);
	}

	@Test
	@DisplayName("로그인이 필요한 API도 쿼리가 UTF-8이 아니면 400이다")
	void malformedQueryOnProtectedApi() throws Exception {
		Reply reply = get("/api/v1/members/me?x=%BF%C0");

		assertBadParameter(reply);
	}

	@Test
	@DisplayName("로그인이 필요한 API에 토큰 없이 오면 여전히 401이다")
	void protectedApiStillNeedsLogin() throws Exception {
		Reply reply = get("/api/v1/members/me");

		assertThat(reply.status()).isEqualTo(401);
		assertThat(reply.body().get("message").asString()).isEqualTo("인증이 필요합니다.");
	}

	@Test
	@DisplayName("필터가 낸 오류는 /error를 거쳐도 그 상태로 공통 응답 형식에 담기고 예외 문구를 싣지 않는다")
	void filterErrorKeepsItsStatus() throws Exception {
		// 없는 제공자로 소셜 로그인을 시작하면 Spring Security가 500으로 /error에 넘긴다
		Reply reply = get("/oauth2/authorization/unknown");

		assertThat(reply.status()).isEqualTo(500);
		assertThat(reply.body().get("success").asBoolean()).isFalse();
		assertThat(reply.body().get("status").asInt()).isEqualTo(500);
		assertThat(reply.body().get("message").asString()).isEqualTo("서버 오류가 발생했습니다.");
		assertThat(reply.body().has("timestamp")).isFalse();
		assertThat(reply.body().has("trace")).isFalse();
	}

	@Test
	@DisplayName("/error를 직접 부르면 로그인이 필요하다")
	void errorPathIsNotPublic() throws Exception {
		Reply reply = get("/error");

		assertThat(reply.status()).isEqualTo(401);
	}

	private void assertBadParameter(Reply reply) {
		assertThat(reply.status()).isEqualTo(400);
		assertThat(reply.body().get("success").asBoolean()).isFalse();
		assertThat(reply.body().get("status").asInt()).isEqualTo(400);
		assertThat(reply.body().get("message").asString()).isEqualTo(BAD_PARAMETER_MESSAGE);
	}

	private Reply get(String pathAndQuery) throws IOException, InterruptedException {
		HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + pathAndQuery)).build();
		HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
		return new Reply(response.statusCode(), objectMapper.readTree(response.body()));
	}

	private record Reply(int status, JsonNode body) {
	}
}
