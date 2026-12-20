package xyz.ncookie.stargazer.mcp;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.UnsupportedEncodingException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

import com.jayway.jsonpath.JsonPath;

import xyz.ncookie.stargazer.support.IntegrationTestSupport;
import xyz.ncookie.stargazer.support.OpenMeteoNight;
import xyz.ncookie.stargazer.support.SkyGridFiles;

/**
 * MCP 서버를 실제 JSON-RPC로 부른다. 응답은 공통 봉투 없이 JSON-RPC 그대로여야 하고, 도구의 실패는 HTTP 오류가 아니라
 * isError가 참인 도구 결과로 와야 한다.
 *
 * 밤은 2026-11-09(삭)이고 모든 자리를 맑게 준다. 등급과 값은 밤 추천 API 테스트와 같은 예보에서 나온 지금의 결과다.
 */
class McpServerTest extends IntegrationTestSupport {

	private static final LocalDate NIGHT = LocalDate.of(2026, 11, 9);
	private static final String SITE = "http://localhost:3000";
	private static final long ANBANDEGI = 1L;

	@Autowired
	private JdbcTemplate jdbcTemplate;

	@BeforeEach
	void setUp() {
		clock.setTo(Instant.parse("2026-11-09T08:30:00Z")); // 한국 시간 오후 5시 30분
	}

	@Nested
	@DisplayName("호출 세기")
	class Counting {

		@BeforeEach
		void clearCounts() {
			jdbcTemplate.update("DELETE FROM usage_daily");
		}

		@Test
		@DisplayName("도구를 부를 때마다 그 도구의 하루 수를 올리고, 오류 결과도 센다")
		void countsEveryCall() {
			toolResult("search_spots", "{\"query\":\"안반데기\"}");
			toolError("search_spots", "{\"query\":\" \"}");
			toolError("get_week_outlook", "{\"spot_id\":999999}");
			rpc("tools/list", "{}");

			assertThat(jdbcTemplate.queryForList(
				"SELECT CONCAT(kind, ' ', name, ' ', count) FROM usage_daily WHERE usage_date = '2026-11-09' ORDER BY name",
				String.class))
				.containsExactly("MCP_TOOL get_week_outlook 1", "MCP_TOOL search_spots 2");
		}
	}

	@Nested
	@DisplayName("프로토콜")
	class Protocol {

		@Test
		@DisplayName("initialize에 서버 이름과 안내, 도구와 자원 능력을 알린다")
		void initialize() {
			String body = rpc("initialize", """
				{"protocolVersion":"2025-06-18","capabilities":{},"clientInfo":{"name":"test","version":"1"}}""");

			assertThat((String) JsonPath.read(body, "$.jsonrpc")).isEqualTo("2.0");
			assertThat((String) JsonPath.read(body, "$.result.serverInfo.name")).isEqualTo("byeolbolil");
			assertThat((String) JsonPath.read(body, "$.result.instructions")).contains("South Korea", "url", "ratingScale",
				"recommend_stargazing_spots", "end_date");
			Map<String, Object> capabilities = JsonPath.read(body, "$.result.capabilities");
			assertThat(capabilities).containsKeys("tools", "resources").doesNotContainKeys("prompts", "completions");
			// 공통 응답 봉투로 감싸지 않는다
			assertThat((Map<String, Object>) JsonPath.read(body, "$")).doesNotContainKeys("success", "data");
		}

		@Test
		@DisplayName("tools/list에 다섯 도구와 인자, 읽기 전용 표시가 있다")
		void listTools() {
			String body = rpc("tools/list", "{}");

			assertThat((List<String>) JsonPath.read(body, "$.result.tools[*].name")).containsExactlyInAnyOrder(
				"recommend_stargazing_spots", "get_week_outlook", "search_spots", "get_sky_brightness",
				"get_upcoming_sky_events");
			assertThat((List<Boolean>) JsonPath.read(body, "$.result.tools[*].annotations.readOnlyHint"))
				.hasSize(5).containsOnly(true);

			Map<String, Object> recommend = tool(body, "recommend_stargazing_spots");
			assertThat((Map<String, Object>) JsonPath.read(recommend, "$.inputSchema.properties")).containsOnlyKeys(
				"date", "end_date", "origin_latitude", "origin_longitude", "max_travel_minutes", "limit");
			assertThat((List<String>) JsonPath.read(recommend, "$.inputSchema.required")).isEmpty();

			assertThat((List<String>) JsonPath.read(tool(body, "get_sky_brightness"), "$.inputSchema.required"))
				.containsExactlyInAnyOrder("latitude", "longitude");
			assertThat((List<String>) JsonPath.read(tool(body, "search_spots"), "$.inputSchema.required"))
				.containsExactly("query");
			assertThat((List<String>) JsonPath.read(tool(body, "get_week_outlook"), "$.inputSchema.required"))
				.isEmpty();
		}

		@Test
		@DisplayName("Accept에 JSON과 이벤트 스트림이 함께 없으면 400이다")
		void requiresAcceptHeader() {
			MvcTestResult result = mvc.post().uri("/mcp")
				.contentType(MediaType.APPLICATION_JSON)
				.accept(MediaType.APPLICATION_JSON)
				.content(request("tools/list", "{}"))
				.exchange();

			assertThat(result).hasStatus(400);
		}

		@Test
		@DisplayName("GET은 로그인을 묻지 않고 405로 답한다")
		void getIsNotAllowed() {
			assertThat(mvc.get().uri("/mcp").accept(MediaType.TEXT_EVENT_STREAM).exchange()).hasStatus(405);
		}

		@Test
		@DisplayName("OAuth 메타데이터 경로는 401이 아니라 404다")
		void noOAuthMetadata() {
			for (String path : List.of("/.well-known/oauth-protected-resource",
				"/.well-known/oauth-protected-resource/mcp", "/.well-known/oauth-authorization-server")) {
				assertThat(mvc.get().uri(path).exchange()).as(path).hasStatus(404);
			}
		}
	}

	@Nested
	@DisplayName("결과 카드(MCP Apps)")
	class Card {

		private static final String URI = "ui://byeolbolil/result-card-v6.html";
		private static final String MIME_TYPE = "text/html;profile=mcp-app";

		@Test
		@DisplayName("추천과 일곱 밤 도구만 _meta로 카드를 가리킨다")
		void toolMeta() {
			String body = rpc("tools/list", "{}");

			for (String name : List.of("recommend_stargazing_spots", "get_week_outlook")) {
				Map<String, Object> tool = tool(body, name);
				assertThat((String) JsonPath.read(tool, "$._meta.ui.resourceUri")).as(name).isEqualTo(URI);
				assertThat((String) JsonPath.read(tool, "$._meta['ui/resourceUri']")).as(name).isEqualTo(URI);
			}
			for (String name : List.of("search_spots", "get_sky_brightness", "get_upcoming_sky_events")) {
				assertThat(tool(body, name)).as(name).doesNotContainKey("_meta");
			}
		}

		@Test
		@DisplayName("resources/list에 카드 하나가 MCP Apps의 MIME 형식으로 있다")
		void list() {
			String body = rpc("resources/list", "{}");

			List<Map<String, Object>> resources = JsonPath.read(body, "$.result.resources");
			assertThat(resources).hasSize(1);
			assertThat(resources.get(0)).containsEntry("uri", URI).containsEntry("mimeType", MIME_TYPE);
		}

		@Test
		@DisplayName("resources/read는 카드의 HTML을 같은 MIME 형식과 테두리 설정으로 준다")
		void read() {
			String body = rpc("resources/read", "{\"uri\":\"" + URI + "\"}");

			Map<String, Object> contents = JsonPath.read(body, "$.result.contents[0]");
			assertThat(contents).containsEntry("uri", URI).containsEntry("mimeType", MIME_TYPE);
			assertThat((String) contents.get("text")).startsWith("<!DOCTYPE html>").contains("ui/initialize");
			assertThat((Boolean) JsonPath.read(contents, "$._meta.ui.prefersBorder")).isFalse();
		}

		@ParameterizedTest
		@ValueSource(strings = {"result-card", "result-card-v2", "result-card-v3", "result-card-v4", "result-card-v5"})
		@DisplayName("예전 번호의 주소로 물어도 지금의 카드를 그 주소로 준다")
		void readEarlierVersion(String card) {
			String uri = "ui://byeolbolil/" + card + ".html";

			Map<String, Object> earlier = JsonPath.read(
				rpc("resources/read", "{\"uri\":\"" + uri + "\"}"), "$.result.contents[0]");

			String current = JsonPath.read(
				rpc("resources/read", "{\"uri\":\"" + URI + "\"}"), "$.result.contents[0].text");
			assertThat(earlier).containsEntry("uri", uri).containsEntry("mimeType", MIME_TYPE).containsEntry("text", current);
		}

		@Test
		@DisplayName("카드를 붙여도 도구 결과는 JSON 글 하나 그대로다")
		void resultUnchanged() {
			stubClearNight();

			String body = rpc("tools/call", "{\"name\":\"recommend_stargazing_spots\",\"arguments\":{}}");

			assertThat((List<?>) JsonPath.read(body, "$.result.content")).hasSize(1);
			assertThat((Map<String, Object>) JsonPath.read(body, "$.result")).doesNotContainKey("structuredContent");
		}
	}

	@Nested
	@DisplayName("recommend_stargazing_spots")
	class Recommend {

		@Test
		@DisplayName("좋은 순서의 명소를 등급 이름과 웹 화면 주소와 함께 준다")
		void places() {
			stubClearNight();

			String result = toolResult("recommend_stargazing_spots", "{}");

			assertThat((String) JsonPath.read(result, "$.date")).isEqualTo("2026-11-09");
			assertThat((String) JsonPath.read(result, "$.forecastSource")).isEqualTo("OPEN_METEO");
			assertThat((String) JsonPath.read(result, "$.siteUrl")).isEqualTo(SITE + "/?ref=mcp");
			assertThat((List<Integer>) JsonPath.read(result, "$.places[*].rank")).containsExactly(1, 2, 3, 4, 5);

			assertThat((String) JsonPath.read(result, "$.ratingScale"))
				.isEqualTo("★★★ 별 보기 아주 좋아요 · ★★☆ 별 보기 좋아요 · ★☆☆ 별 보기 아쉬워요 · ☁ 별 보기 어려워요");

			Map<String, Object> first = JsonPath.read(result, "$.places[0]");
			assertThat(first)
				.containsEntry("level", "STRONG")
				.containsEntry("levelLabel", "별 보기 아주 좋아요")
				.containsEntry("stars", 3)
				.containsEntry("rating", "★★★")
				.containsKeys("spotId", "name", "address", "viewpoint", "description", "bestWindow", "skyGrade",
					"skyRank", "moon")
				.doesNotContainKeys("hours", "links", "videos", "points", "amenities", "guide", "travel");
			assertThat((String) first.get("url"))
				.isEqualTo(SITE + "/s/" + first.get("spotId") + "/2026-11-09?ref=mcp");
		}

		@Test
		@DisplayName("출발지를 주면 이동 추정이 붙고, 한도와 개수를 따른다")
		void origin() {
			stubClearNight();

			String result = toolResult("recommend_stargazing_spots", """
				{"date":"2026-11-09","origin_latitude":37.5665,"origin_longitude":126.978,
				 "max_travel_minutes":120,"limit":3}""");

			List<Map<String, Object>> places = JsonPath.read(result, "$.places");
			assertThat(places).hasSizeLessThanOrEqualTo(3).isNotEmpty();
			assertThat((List<Integer>) JsonPath.read(result, "$.places[*].travel.minutes"))
				.allSatisfy(minutes -> assertThat(minutes).isLessThanOrEqualTo(120));
			assertThat((Integer) JsonPath.read(result, "$.excludedByTravelCount")).isPositive();
		}

		@Test
		@DisplayName("잘못된 인자는 한국어 문구의 오류 결과로 돌려준다")
		void invalidArguments() {
			assertThat(toolError("recommend_stargazing_spots", "{\"limit\":11}"))
				.isEqualTo("장소 수는 1에서 10 사이여야 합니다.");
			assertThat(toolError("recommend_stargazing_spots", "{\"origin_latitude\":37.5}"))
				.isEqualTo("출발지는 위도와 경도를 함께 보내야 합니다.");
			assertThat(toolError("recommend_stargazing_spots", "{\"date\":\"11월 9일\"}"))
				.isEqualTo("날짜는 yyyy-MM-dd 형식으로 보내야 합니다.");
			assertThat(toolError("recommend_stargazing_spots", "{\"date\":\"2026-11-20\"}"))
				.isEqualTo("오늘 밤부터 7일 안의 밤만 볼 수 있어요.");
			assertThat(toolError("recommend_stargazing_spots", "{\"date\":\"2026-11-20\",\"end_date\":\"2026-11-21\"}"))
				.isEqualTo("오늘 밤부터 7일 안의 밤만 볼 수 있어요.");
			assertThat(toolError("recommend_stargazing_spots", "{\"date\":\"2026-11-11\",\"end_date\":\"2026-11-10\"}"))
				.isEqualTo("마지막 밤은 첫 밤보다 앞설 수 없어요.");
		}

		@Test
		@DisplayName("여러 밤을 물으면 장소마다 가장 좋은 밤을 골라 그 밤의 날짜와 주소를 준다")
		void severalNights() {
			stubNights(100, 100, 0, 100, 100, 100, 100);

			String result = toolResult("recommend_stargazing_spots", "{\"end_date\":\"2026-11-15\"}");

			assertThat((String) JsonPath.read(result, "$.date")).isEqualTo("2026-11-09");
			assertThat((String) JsonPath.read(result, "$.endDate")).isEqualTo("2026-11-15");
			assertThat((List<String>) JsonPath.read(result, "$.places[*].date")).hasSize(5).containsOnly("2026-11-11");
			Map<String, Object> first = JsonPath.read(result, "$.places[0]");
			assertThat(first).containsEntry("rank", 1).containsEntry("level", "STRONG");
			assertThat((String) first.get("url")).isEqualTo(SITE + "/s/" + first.get("spotId") + "/2026-11-11?ref=mcp");
		}

		@Test
		@DisplayName("마지막 밤 뒤의 맑은 밤은 보지 않고, 하늘이 똑같으면 이른 밤을 고른다")
		void nightsOutsideTheRange() {
			stubNights(100, 100, 0, 100, 100, 100, 100);

			String result = toolResult("recommend_stargazing_spots", "{\"end_date\":\"2026-11-10\"}");

			// 두 밤이 모두 밤새 흐려서 늘어놓을 곳이 없고, 맑은 11일은 다음 기회로만 알린다
			assertThat((List<?>) JsonPath.read(result, "$.places")).isEmpty();
			assertThat((Map<String, Object>) JsonPath.read(result, "$.skip"))
				.containsEntry("reason", "구름이 많아서 별을 보기 어려워요.")
				.containsEntry("next", "11월 11일 수요일 밤은 예보가 좋아요. 그때를 노려 보세요.")
				.containsEntry("nextGoodNight", "2026-11-11")
				.doesNotContainKeys("darkFrom", "darkUntil", "forecastFrom");
		}

		@Test
		@DisplayName("예보가 닿는 밤이 모두 흐리면 달이 방해하지 않는 다음 기간과 그 예보를 볼 수 있는 날을 준다")
		void skipToDarkPeriod() {
			stubNights(100, 100, 100, 100, 100, 100, 100);

			String result = toolResult("recommend_stargazing_spots", "{\"end_date\":\"2026-11-15\"}");

			Map<String, Object> skip = JsonPath.read(result, "$.skip");
			LocalDate from = LocalDate.parse((String) skip.get("darkFrom"));
			LocalDate until = LocalDate.parse((String) skip.get("darkUntil"));
			// 11월 24일이 보름, 12월 9일이 삭이다
			assertThat(from).isBetween(LocalDate.of(2026, 11, 27), LocalDate.of(2026, 12, 1));
			assertThat(until).isBetween(LocalDate.of(2026, 12, 12), LocalDate.of(2026, 12, 16));
			assertThat(skip).containsEntry("forecastFrom", from.minusDays(6).toString()).doesNotContainKey("nextGoodNight");
			assertThat((String) skip.get("next")).startsWith("달빛이 약한 11월 ").contains("12월 ");
		}

		@Test
		@DisplayName("맑아도 보름 무렵이면 나갈 만한 밤으로 보지 않고, 갈 곳은 세 곳까지만 준다")
		void skipBrightMoon() {
			clock.setTo(Instant.parse("2026-11-22T08:30:00Z"));
			externalApi.openMeteoModelMetaReturns("meta-ecmwf-ifs-20261123.json");
			externalApi.openMeteoForecastReturnsBodyForOthers(
				OpenMeteoNight.nights(LocalDate.of(2026, 11, 22), 0, 0, 0, 100, 100, 100, 100));

			String result = toolResult("recommend_stargazing_spots", "{\"end_date\":\"2026-11-24\"}");

			assertThat((String) JsonPath.read(result, "$.skip.reason")).isEqualTo("맑은 밤에도 달이 밝아서 별이 적게 보여요.");
			assertThat((List<String>) JsonPath.read(result, "$.places[*].level")).hasSize(3).containsOnly("GOOD");
		}

		@Test
		@DisplayName("나갈 만한 밤이 있으면 안내가 없고, 달은 비율 없이 이름으로 적는다")
		void noSkipAndMoonName() {
			stubClearNight();

			String result = toolResult("recommend_stargazing_spots", "{\"end_date\":\"2026-11-15\"}");

			assertThat((Map<String, Object>) JsonPath.read(result, "$")).doesNotContainKey("skip");
			assertThat((Map<String, Object>) JsonPath.read(result, "$.places[0].moon"))
				.containsKey("phase").doesNotContainKeys("illuminatedFraction", "waxing");
		}

		@Test
		@DisplayName("예보가 닿지 않는 마지막 밤은 닿는 밤까지로 줄인다")
		void endDateBeyondForecast() {
			stubClearNight();

			String result = toolResult("recommend_stargazing_spots", "{\"end_date\":\"2026-11-30\"}");

			assertThat((String) JsonPath.read(result, "$.endDate")).isEqualTo("2026-11-15");
		}

		@Test
		@DisplayName("하룻밤을 물으면 장소에 날짜가 따로 붙지 않는다")
		void oneNightHasNoPlaceDate() {
			stubClearNight();

			String result = toolResult("recommend_stargazing_spots", "{\"date\":\"2026-11-09\"}");

			assertThat((Map<String, Object>) JsonPath.read(result, "$")).doesNotContainKey("endDate");
			assertThat((Map<String, Object>) JsonPath.read(result, "$.places[0]")).doesNotContainKey("date");
		}
	}

	@Nested
	@DisplayName("get_week_outlook")
	class WeekOutlook {

		@Test
		@DisplayName("명소의 일곱 밤을 밤마다의 주소와 함께 준다")
		void spot() {
			stubClearNight();

			String result = toolResult("get_week_outlook", "{\"spot_id\":" + ANBANDEGI + "}");

			assertThat((String) JsonPath.read(result, "$.name")).isEqualTo("강릉 안반데기");
			assertThat((String) JsonPath.read(result, "$.kind")).isEqualTo("OPEN_SITE");
			assertThat((String) JsonPath.read(result, "$.url")).isEqualTo(SITE + "/s/1?ref=mcp");
			assertThat((List<String>) JsonPath.read(result, "$.nights[*].date")).hasSize(7).startsWith("2026-11-09");
			assertThat((String) JsonPath.read(result, "$.nights[0].levelLabel")).isNotBlank();
			assertThat((Integer) JsonPath.read(result, "$.nights[0].stars")).isBetween(0, 3);
			assertThat((String) JsonPath.read(result, "$.nights[0].rating")).isNotBlank();
			assertThat((String) JsonPath.read(result, "$.ratingScale")).startsWith("★★★ 별 보기 아주 좋아요");
			assertThat((String) JsonPath.read(result, "$.nights[0].url")).isEqualTo(SITE + "/s/1/2026-11-09?ref=mcp");
			assertThat((Map<String, Object>) JsonPath.read(result, "$.nights[0]")).doesNotContainKey("hours");
		}

		@Test
		@DisplayName("좌표로 물으면 명소 이름 대신 지역 이름과 그 자리의 주소를 준다")
		void point() {
			stubClearNight();
			externalApi.photonReverseReturns("reverse-anbandegi-20261125.json");

			String result = toolResult("get_week_outlook", "{\"latitude\":37.62633,\"longitude\":128.73942}");

			assertThat((Map<String, Object>) JsonPath.read(result, "$")).doesNotContainKeys("spotId", "name");
			assertThat((String) JsonPath.read(result, "$.areaName")).isEqualTo("강릉시 왕산면");
			assertThat((String) JsonPath.read(result, "$.nights[0].url"))
				.isEqualTo(SITE + "/at/37.6263,128.7394/2026-11-09?ref=mcp");
		}

		@Test
		@DisplayName("지역 이름을 찾지 못해도 일곱 밤은 준다")
		void pointWithoutAreaName() {
			stubClearNight();
			externalApi.photonReverseFails();

			String result = toolResult("get_week_outlook", "{\"latitude\":37.62633,\"longitude\":128.73942}");

			assertThat((Map<String, Object>) JsonPath.read(result, "$")).doesNotContainKey("areaName");
			assertThat((List<String>) JsonPath.read(result, "$.nights[*].date")).hasSize(7);
		}

		@Test
		@DisplayName("없는 명소와 빠진 위치는 오류 결과다")
		void errors() {
			assertThat(toolError("get_week_outlook", "{\"spot_id\":999999}")).isEqualTo("없는 명소입니다.");
			assertThat(toolError("get_week_outlook", "{}")).isEqualTo("명소 ID나 위도와 경도를 보내야 합니다.");
			assertThat(toolError("get_week_outlook", "{\"spot_id\":1,\"latitude\":37.5,\"longitude\":127.0}"))
				.isEqualTo("명소 ID와 좌표는 함께 보낼 수 없습니다.");
		}
	}

	@Nested
	@DisplayName("search_spots")
	class SearchSpots {

		@Test
		@DisplayName("이름으로 찾은 명소의 ID와 주소를 준다")
		void byName() {
			String result = toolResult("search_spots", "{\"query\":\"안반데기\"}");

			Map<String, Object> spot = JsonPath.read(result, "$.spots[0]");
			assertThat(spot)
				.containsEntry("spotId", 1)
				.containsEntry("name", "강릉 안반데기")
				.containsEntry("kind", "OPEN_SITE")
				.containsEntry("url", SITE + "/s/1?ref=mcp")
				.containsKeys("address", "description");
		}

		@Test
		@DisplayName("종류를 고르면 그 종류만 찾는다")
		void byKind() {
			List<String> openSites = JsonPath.read(toolResult("search_spots", "{\"query\":\"천문대\"}"),
				"$.spots[*].name");
			List<String> facilities = JsonPath.read(
				toolResult("search_spots", "{\"query\":\"천문대\",\"kind\":\"FACILITY\"}"), "$.spots[*].name");

			assertThat(openSites).contains("화천 조경철천문대").doesNotContain("영월 별마로천문대");
			assertThat(facilities).contains("영월 별마로천문대").doesNotContain("화천 조경철천문대");
		}

		@Test
		@DisplayName("빈 말과 모르는 종류는 오류 결과다")
		void errors() {
			assertThat(toolError("search_spots", "{\"query\":\" \"}")).isEqualTo("찾을 명소의 이름이나 지역을 보내야 합니다.");
			assertThat(toolError("search_spots", "{\"query\":\"강원\",\"kind\":\"PARK\"}"))
				.isEqualTo("명소 종류는 OPEN_SITE나 FACILITY여야 합니다.");
		}
	}

	@Nested
	@DisplayName("get_sky_brightness와 get_upcoming_sky_events")
	class SkyTools {

		@Test
		@DisplayName("한 자리의 하늘 밝기를 그 자리의 주소와 함께 준다")
		void skyBrightness() {
			String result = toolResult("get_sky_brightness", "{\"latitude\":37.62633,\"longitude\":128.73942}");

			assertThat((Map<String, Object>) JsonPath.read(result, "$"))
				.containsEntry("skyClass", "RURAL")
				.containsEntry("litSurroundings", false)
				.containsEntry("supported", true)
				.containsEntry("url", SITE + "/at/37.6263,128.7394?ref=mcp")
				.containsKeys("skyBrightness", "skyRank")
				.doesNotContainKey("skyRankCountry");
			assertThat((Map<String, Object>) JsonPath.read(result, "$.lightsInView"))
				.containsEntry("median", 0.14)
				.containsEntry("max", 0.37)
				.containsEntry("view", "NONE");
		}

		@Test
		@DisplayName("한국 밖도 세계 자료로 하늘 밝기와 그 나라 안의 순위를 주고, 밤 평가는 없다고 알린다")
		void skyBrightnessAbroad() {
			externalApi.skyChunkReturns("N50E000", SkyGridFiles.uniform(50, 0, 5, 2, 2, (short) 500, (short) -1000));

			String result = toolResult("get_sky_brightness", "{\"latitude\":48.85,\"longitude\":2.35}");

			assertThat((Map<String, Object>) JsonPath.read(result, "$"))
				.containsEntry("skyClass", "RURAL")
				.containsEntry("supported", false)
				.containsEntry("skyRank", 90)
				.containsEntry("skyRankCountry", "프랑스")
				.doesNotContainKey("lightsInView");
		}

		@Test
		@DisplayName("자료가 없는 곳과 빠진 좌표는 오류 결과다")
		void skyErrors() {
			// 빠진 필수 인자는 MCP SDK가 입력 스키마로 먼저 막는다. 문구는 SDK의 것이다
			assertThat(toolError("get_sky_brightness", "{\"latitude\":37.5}")).contains("longitude");
			// 세계 조각도 없는 극지방. 조각을 받으러 가지 않는다
			assertThat(toolError("get_sky_brightness", "{\"latitude\":85.0,\"longitude\":20.0}"))
				.isEqualTo("이 위치는 하늘 밝기 자료가 없어요.");
		}

		@Test
		@DisplayName("다가오는 현상을 그 자리에서 보이는 구간과 함께 준다")
		void events() {
			clock.setTo(Instant.parse("2026-12-08T08:30:00Z"));

			String result = toolResult("get_upcoming_sky_events", "{\"latitude\":37.62633,\"longitude\":128.73942}");

			Map<String, Object> first = JsonPath.read(result, "$.events[0]");
			assertThat(first).containsEntry("night", "2026-12-14").containsEntry("withinForecast", true)
				.containsKey("moon");
			assertThat((String) JsonPath.read(result, "$.events[0].event.id")).isEqualTo("2026-geminids");
			assertThat((List<?>) JsonPath.read(result, "$.events[0].event.visible")).isNotEmpty();
		}
	}

	// ---- 준비 ----

	private void stubClearNight() {
		stubNights(0, 0, 0, 0, 0, 0, 0);
	}

	/** 모든 자리에 같은 일곱 밤을 준다. 값은 NIGHT부터 밤마다의 총운량(%)이다 */
	private void stubNights(int... clouds) {
		externalApi.openMeteoModelMetaReturns("meta-ecmwf-ifs-20261123.json");
		externalApi.openMeteoForecastReturnsBodyForOthers(OpenMeteoNight.nights(NIGHT, clouds));
	}

	private String rpc(String method, String params) {
		MvcTestResult result = mvc.post().uri("/mcp")
			.contentType(MediaType.APPLICATION_JSON)
			.header("Accept", "application/json, text/event-stream")
			.content(request(method, params))
			.exchange();
		assertThat(result).hasStatusOk();
		try {
			return result.getResponse().getContentAsString(StandardCharsets.UTF_8);
		} catch (UnsupportedEncodingException e) {
			throw new IllegalStateException(e);
		}
	}

	private static String request(String method, String params) {
		return "{\"jsonrpc\":\"2.0\",\"id\":1,\"method\":\"" + method + "\",\"params\":" + params + "}";
	}

	/** 도구를 불러 성공한 결과의 JSON 글을 돌려준다 */
	private String toolResult(String name, String arguments) {
		String body = rpc("tools/call", "{\"name\":\"" + name + "\",\"arguments\":" + arguments + "}");
		Map<String, Object> result = JsonPath.read(body, "$.result");
		assertThat(result.get("isError")).as(body).isNotEqualTo(true);
		return JsonPath.read(body, "$.result.content[0].text");
	}

	/** 도구를 불러 오류 결과의 문구를 돌려준다 */
	private String toolError(String name, String arguments) {
		String body = rpc("tools/call", "{\"name\":\"" + name + "\",\"arguments\":" + arguments + "}");
		assertThat((Boolean) JsonPath.read(body, "$.result.isError")).as(body).isTrue();
		return JsonPath.read(body, "$.result.content[0].text");
	}

	private static Map<String, Object> tool(String listBody, String name) {
		List<Map<String, Object>> tools = JsonPath.read(listBody, "$.result.tools[?(@.name == '" + name + "')]");
		assertThat(tools).hasSize(1);
		return tools.get(0);
	}
}
