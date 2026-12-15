package xyz.ncookie.stargazer.mcp;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import io.modelcontextprotocol.spec.McpSchema.TextResourceContents;

/**
 * 결과 카드의 HTML은 호스트가 가장 좁은 CSP(밖으로 나가는 요청 없음)로 띄운다. 그래서 밖의 파일을 부르거나 사람의 데이터를
 * 남기는 코드가 들어가면 카드가 깨지거나 약속을 어기게 되므로 글자로 막는다.
 */
class ResultCardTest {

	private final ResultCard card = new ResultCard();

	@Test
	@DisplayName("카드는 밖의 파일이나 네트워크를 부르지 않고 저장소도 쓰지 않는다")
	void selfContained() {
		String html = text().toLowerCase(java.util.Locale.ROOT);

		for (String forbidden : List.of("src=", "href=", "@import", "url(", "fetch(", "xmlhttprequest", "websocket",
			"eventsource", "sendbeacon", "localstorage", "sessionstorage", "indexeddb", "document.cookie", "<link",
			"<img", "<iframe")) {
			assertThat(html).as(forbidden).doesNotContain(forbidden);
		}
	}

	@Test
	@DisplayName("명세의 이름으로 호스트와 인사하고 높이를 알리며 링크는 호스트에 열어 달라고 한다")
	void speaksTheProtocol() {
		assertThat(text()).contains("\"ui/initialize\"", "\"ui/notifications/initialized\"",
			"\"ui/notifications/tool-result\"", "\"ui/notifications/size-changed\"", "\"ui/open-link\"",
			"\"2026-01-26\"", "별볼일에서 보기");
	}

	@Test
	@DisplayName("자원은 ui:// 주소와 MCP Apps의 MIME 형식으로 읽힌다")
	void resource() {
		TextResourceContents contents = (TextResourceContents) card.read().contents().get(0);

		assertThat(contents.uri()).isEqualTo("ui://byeolbolil/result-card-v5.html");
		assertThat(contents.mimeType()).isEqualTo("text/html;profile=mcp-app");
		assertThat(new ResultCard.ToolMeta().getMeta()).containsKey("ui").containsEntry("ui/resourceUri", contents.uri());
	}

	private String text() {
		return ((TextResourceContents) card.read().contents().get(0)).text();
	}
}
