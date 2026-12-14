package xyz.ncookie.stargazer.domain.usage.controller;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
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
 * 화면 안에서 일어난 일 세기, 그리고 새로 늘어난 방문 출처.
 */
class EventApiTest extends IntegrationTestSupport {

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
		// 한국 시간 2026-12-15 00:30. UTC로는 아직 14일이다
		clock.setTo(Instant.parse("2026-12-14T15:30:00Z"));
	}

	@AfterEach
	void tearDown() {
		members.forEach(memberRepository::deleteById);
	}

	@Test
	@DisplayName("로그인 없이 부르고, 한국 날짜의 이름 줄을 올린다. 같은 이름은 대소문자와 상관없이 더해진다")
	void counts() {
		assertThat(event("{\"name\":\"PLACE_OPEN\"}")).hasStatusOk().bodyJson()
			.extractingPath("$.success").isEqualTo(true);
		assertThat(count("2026-12-15", "EVENT", "PLACE_OPEN")).isEqualTo(1);

		assertThat(event("{\"name\":\"place_open\"}")).hasStatusOk();
		assertThat(count("2026-12-15", "EVENT", "PLACE_OPEN")).isEqualTo(2);

		assertThat(event("{\"name\":\"DIRECTIONS\"}")).hasStatusOk();
		assertThat(count("2026-12-15", "EVENT", "DIRECTIONS")).isEqualTo(1);
		assertThat(rows()).isEqualTo(2);
	}

	@Test
	@DisplayName("목록에 없는 이름과 빠진 이름은 400이고 세지 않는다")
	void rejectsUnknown() {
		assertThat(event("{\"name\":\"CLICK_ANYTHING\"}")).hasStatus(400).bodyJson()
			.extractingPath("$.message").isEqualTo("요청 본문을 읽을 수 없습니다.");
		assertThat(event("{}")).hasStatus(400).bodyJson()
			.extractingPath("$.data.name").isEqualTo("이름을 보내야 합니다.");
		assertThat(rows()).isZero();
	}

	@Test
	@DisplayName("웹 화면의 주소에서 보내는 교차 출처 요청을 받는다")
	void cors() {
		MvcTestResult preflight = mvc.options().uri("/api/v1/events")
			.header(HttpHeaders.ORIGIN, SITE)
			.header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST")
			.header(HttpHeaders.ACCESS_CONTROL_REQUEST_HEADERS, "content-type")
			.exchange();
		assertThat(preflight).hasStatusOk();
		assertThat(preflight.getResponse().getHeader(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN)).isEqualTo(SITE);

		MvcTestResult actual = mvc.post().uri("/api/v1/events")
			.header(HttpHeaders.ORIGIN, SITE)
			.contentType(MediaType.APPLICATION_JSON)
			.content("{\"name\":\"SAVE\"}")
			.exchange();
		assertThat(actual).hasStatusOk();
		assertThat(actual.getResponse().getHeader(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN)).isEqualTo(SITE);
	}

	@Test
	@DisplayName("새 방문 출처는 대소문자를 가리지 않고 출처:화면 줄을 올린다")
	void newVisitSources() {
		for (String source : List.of("share", "kakao", "insta", "threads", "naver", "cafe")) {
			assertThat(visit("{\"source\":\"" + source + "\",\"landing\":\"SPOT\"}")).hasStatusOk();
			assertThat(count("2026-12-15", "VISIT", source.toUpperCase() + ":SPOT")).isEqualTo(1);
		}
		assertThat(visit("{\"source\":\"Share\",\"landing\":\"HOME\"}")).hasStatusOk();
		assertThat(count("2026-12-15", "VISIT", "SHARE:HOME")).isEqualTo(1);
	}

	@Test
	@DisplayName("관리자 집계에 EVENT 줄이 종류 순서로 함께 나온다")
	void adminListsEvents() {
		visit("{\"source\":\"share\",\"landing\":\"SPOT\"}");
		event("{\"name\":\"PLACE_OPEN\"}");
		event("{\"name\":\"PLACE_OPEN\"}");
		event("{\"name\":\"ALERT_ON\"}");

		Member admin = memberRepository.save(Member.builder()
			.email("event-admin@example.com").password("password").nickname("이벤트관리").role(Role.ADMIN).build());
		members.add(admin.getId());
		MvcTestResult result = mvc.get().uri("/api/v1/admin/usage")
			.param("from", "2026-12-15").param("to", "2026-12-15")
			.header(HttpHeaders.AUTHORIZATION, "Bearer " + jwtTokenProvider.createAccessToken(admin.getId()))
			.exchange();

		assertThat(result).hasStatusOk().bodyJson().extractingPath("$.data[*].kind")
			.asArray().containsExactly("EVENT", "EVENT", "VISIT");
		assertThat(result).bodyJson().extractingPath("$.data[*].name")
			.asArray().containsExactly("ALERT_ON", "PLACE_OPEN", "SHARE:SPOT");
		assertThat(result).bodyJson().extractingPath("$.data[1]").asMap()
			.containsEntry("kind", "EVENT").containsEntry("count", 2);
	}

	private MvcTestResult event(String body) {
		return mvc.post().uri("/api/v1/events").contentType(MediaType.APPLICATION_JSON).content(body).exchange();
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
