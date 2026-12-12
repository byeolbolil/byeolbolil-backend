package xyz.ncookie.stargazer.domain.usage.controller;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

import xyz.ncookie.stargazer.domain.member.entity.Member;
import xyz.ncookie.stargazer.domain.member.entity.Role;
import xyz.ncookie.stargazer.domain.member.repository.MemberRepository;
import xyz.ncookie.stargazer.global.security.jwt.JwtTokenProvider;
import xyz.ncookie.stargazer.support.IntegrationTestSupport;

/**
 * 바깥 링크로 들어온 방문 세기와 관리자의 하루 집계 읽기.
 */
class VisitApiTest extends IntegrationTestSupport {

	private static final String SITE = "https://www.byeolbolil.com";

	@Autowired
	private JdbcTemplate jdbcTemplate;

	@Autowired
	private MemberRepository memberRepository;

	@Autowired
	private JwtTokenProvider jwtTokenProvider;

	private final List<Long> members = new ArrayList<>();

	@BeforeEach
	void setUp() {
		jdbcTemplate.update("DELETE FROM usage_daily");
		// 한국 시간 2026-12-13 00:30. UTC로는 아직 12일이다
		clock.setTo(Instant.parse("2026-12-12T15:30:00Z"));
	}

	@AfterEach
	void tearDown() {
		members.forEach(memberRepository::deleteById);
	}

	@Nested
	@DisplayName("POST /api/v1/visits")
	class Record {

		@Test
		@DisplayName("로그인 없이 부르고, 한국 날짜의 출처:화면 줄을 하나씩 올린다")
		void counts() {
			assertThat(visit("{\"source\":\"mcp\",\"landing\":\"SPOT\"}")).hasStatusOk().bodyJson()
				.extractingPath("$.success").isEqualTo(true);
			assertThat(count("2026-12-13", "VISIT", "MCP:SPOT")).isEqualTo(1);

			// 대소문자를 가리지 않고 같은 줄을 올린다
			assertThat(visit("{\"source\":\"MCP\",\"landing\":\"SPOT\"}")).hasStatusOk();
			assertThat(visit("{\"source\":\"Mcp\",\"landing\":\"SPOT\"}")).hasStatusOk();
			assertThat(count("2026-12-13", "VISIT", "MCP:SPOT")).isEqualTo(3);

			assertThat(visit("{\"source\":\"mcp\",\"landing\":\"PLACE\"}")).hasStatusOk();
			assertThat(count("2026-12-13", "VISIT", "MCP:PLACE")).isEqualTo(1);
			assertThat(rows()).isEqualTo(2);
		}

		@Test
		@DisplayName("목록에 없는 출처나 화면, 빠진 값은 400이고 세지 않는다")
		void rejectsUnknown() {
			assertThat(visit("{\"source\":\"google\",\"landing\":\"SPOT\"}")).hasStatus(400);
			assertThat(visit("{\"source\":\"mcp\",\"landing\":\"MAP\"}")).hasStatus(400);
			assertThat(visit("{\"source\":\"mcp\"}")).hasStatus(400).bodyJson()
				.extractingPath("$.data.landing").isEqualTo("처음 연 화면을 보내야 합니다.");
			assertThat(rows()).isZero();
		}

		@Test
		@DisplayName("웹 화면의 주소에서 보내는 교차 출처 요청을 받는다")
		void cors() {
			MvcTestResult preflight = mvc.options().uri("/api/v1/visits")
				.header(HttpHeaders.ORIGIN, SITE)
				.header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST")
				.header(HttpHeaders.ACCESS_CONTROL_REQUEST_HEADERS, "content-type")
				.exchange();
			assertThat(preflight).hasStatusOk();
			assertThat(preflight.getResponse().getHeader(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN)).isEqualTo(SITE);
			assertThat(preflight.getResponse().getHeader(HttpHeaders.ACCESS_CONTROL_ALLOW_METHODS)).contains("POST");

			MvcTestResult actual = mvc.post().uri("/api/v1/visits")
				.header(HttpHeaders.ORIGIN, SITE)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"source\":\"mcp\",\"landing\":\"HOME\"}")
				.exchange();
			assertThat(actual).hasStatusOk();
			assertThat(actual.getResponse().getHeader(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN)).isEqualTo(SITE);
		}
	}

	@Nested
	@DisplayName("GET /api/v1/admin/usage")
	class Read {

		@Test
		@DisplayName("관리자는 기간의 줄을 날짜, 종류, 이름 순으로 읽는다")
		void admin() {
			visit("{\"source\":\"mcp\",\"landing\":\"SPOT\"}");
			visit("{\"source\":\"mcp\",\"landing\":\"SPOT\"}");
			clock.setTo(Instant.parse("2026-12-13T15:30:00Z"));
			visit("{\"source\":\"mcp\",\"landing\":\"HOME\"}");

			MvcTestResult result = read(member(Role.ADMIN), "2026-12-13", "2026-12-14");

			assertThat(result).hasStatusOk().bodyJson().extractingPath("$.data[*].name")
				.asArray().containsExactly("MCP:SPOT", "MCP:HOME");
			assertThat(result).bodyJson().extractingPath("$.data[0]").asMap()
				.containsEntry("date", "2026-12-13").containsEntry("kind", "VISIT").containsEntry("count", 2);
		}

		@Test
		@DisplayName("관리자가 아니면 403, 로그인하지 않으면 401, 기간이 틀리면 400이다")
		void guarded() {
			assertThat(read(member(Role.USER), "2026-12-13", "2026-12-13")).hasStatus(403);
			assertThat(mvc.get().uri("/api/v1/admin/usage").param("from", "2026-12-13").param("to", "2026-12-13")
				.exchange()).hasStatus(401);
			assertThat(read(member(Role.ADMIN), "2026-12-14", "2026-12-13")).hasStatus(400);
			assertThat(read(member(Role.ADMIN), "2026-01-01", "2027-01-02")).hasStatus(400);
		}

		private MvcTestResult read(Member who, String from, String to) {
			return mvc.get().uri("/api/v1/admin/usage").param("from", from).param("to", to)
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + jwtTokenProvider.createAccessToken(who.getId()))
				.exchange();
		}

		private Member member(Role role) {
			Member member = memberRepository.save(Member.builder()
				.email("usage-" + role.name().toLowerCase() + "-" + members.size() + "@example.com")
				.password("password").nickname("집계" + role.name() + members.size()).role(role).build());
			members.add(member.getId());
			return member;
		}
	}

	private MvcTestResult visit(String body) {
		return mvc.post().uri("/api/v1/visits").contentType(MediaType.APPLICATION_JSON).content(body).exchange();
	}

	private Long count(String date, String kind, String name) {
		return jdbcTemplate.queryForObject(
			"SELECT count FROM usage_daily WHERE usage_date = ? AND kind = ? AND name = ?",
			Long.class, LocalDate.parse(date), kind, name);
	}

	private int rows() {
		return jdbcTemplate.queryForObject("SELECT COUNT(*) FROM usage_daily", Integer.class);
	}
}
