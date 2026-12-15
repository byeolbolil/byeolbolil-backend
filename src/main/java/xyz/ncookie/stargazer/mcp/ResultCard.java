package xyz.ncookie.stargazer.mcp;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

import org.springframework.ai.mcp.annotation.McpResource;
import org.springframework.ai.mcp.annotation.context.MetaProvider;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

import io.modelcontextprotocol.spec.McpSchema.ReadResourceResult;
import io.modelcontextprotocol.spec.McpSchema.TextResourceContents;

/**
 * 도구 결과를 대화 안에 카드로 그리는 MCP Apps 화면(확장 {@code io.modelcontextprotocol/ui}, 명세 2026-01-26).
 *
 * 도구는 {@code _meta.ui.resourceUri}로 이 자원을 가리키고, MCP Apps를 아는 호스트는 {@code resources/read}로 HTML을
 * 받아 격리된 iframe에 띄운 뒤 도구 결과를 postMessage로 넘긴다. 모르는 호스트는 _meta를 보지 않으므로 지금처럼 JSON 글만
 * 쓴다. 카드는 그 JSON 글을 그대로 읽어서 그리므로 도구 결과의 모양은 바꾸지 않는다.
 * 명세: https://github.com/modelcontextprotocol/ext-apps/blob/main/specification/2026-01-26/apps.mdx
 */
@Component
public class ResultCard {

	// 호스트(claude.ai)는 이 주소로 HTML을 오래 붙들어, 커넥터를 다시 연결해도 예전 카드를 그린다.
	// result-card.html의 모양을 바꾸면 주소의 번호를 올린다
	static final String URI = "ui://byeolbolil/result-card-v5.html";
	static final String ANY_VERSION_URI = "ui://byeolbolil/{card}.html";
	static final String MIME_TYPE = "text/html;profile=mcp-app";
	static final String PATH = "mcp/ui/result-card.html";

	private final String html;

	public ResultCard() {
		try (InputStream in = new ClassPathResource(PATH).getInputStream()) {
			this.html = new String(in.readAllBytes(), StandardCharsets.UTF_8);
		} catch (IOException e) {
			throw new UncheckedIOException("MCP 결과 카드의 HTML을 읽지 못했습니다. path=" + PATH, e);
		}
	}

	@McpResource(
		uri = URI,
		name = "result_card",
		title = "별볼일 결과 카드",
		description = "Card view for recommend_stargazing_spots and get_week_outlook results (MCP Apps).",
		mimeType = MIME_TYPE,
		metaProvider = ResourceMeta.class
	)
	public ReadResourceResult read() {
		return contentsOf(URI);
	}

	/**
	 * 번호가 다른 주소로 물어도 지금의 카드를 준다. 호스트가 도구 목록을 붙들고 있으면 번호를 올린 뒤에도 예전 주소로
	 * 물어 오는데, 그때 없는 자원이라고 답하면 카드가 뜨지 않는다. 이 서버의 화면은 카드 하나뿐이라 이름은 가리지 않는다.
	 */
	@McpResource(
		uri = ANY_VERSION_URI,
		name = "result_card_any_version",
		title = "별볼일 결과 카드",
		description = "The current result card, served for addresses of earlier versions (MCP Apps).",
		mimeType = MIME_TYPE,
		metaProvider = ResourceMeta.class
	)
	public ReadResourceResult readAnyVersion(String card) {
		return contentsOf(ANY_VERSION_URI.replace("{card}", card));
	}

	private ReadResourceResult contentsOf(String uri) {
		return ReadResourceResult.builder(List.of(
			TextResourceContents.builder(uri, html).mimeType(MIME_TYPE).meta(ResourceMeta.META).build()
		)).build();
	}

	/**
	 * 카드를 쓰는 도구의 _meta. 명세의 {@code ui.resourceUri}에 더해, 명세가 GA 전에 없앤다고 한 예전 키
	 * {@code ui/resourceUri}도 싣는다. 그 키만 읽는 호스트가 아직 있을 수 있어서다.
	 */
	public static class ToolMeta implements MetaProvider {

		@Override
		public Map<String, Object> getMeta() {
			return Map.of("ui", Map.of("resourceUri", URI), "ui/resourceUri", URI);
		}
	}

	/**
	 * 자원의 _meta. 밖으로 나가는 요청이 없으므로 csp는 적지 않아 명세의 가장 좁은 기본값을 받는다.
	 * 카드가 제 바탕과 모서리를 그리므로 호스트의 테두리는 받지 않는다.
	 */
	public static class ResourceMeta implements MetaProvider {

		static final Map<String, Object> META = Map.of("ui", Map.of("prefersBorder", false));

		@Override
		public Map<String, Object> getMeta() {
			return META;
		}
	}
}
