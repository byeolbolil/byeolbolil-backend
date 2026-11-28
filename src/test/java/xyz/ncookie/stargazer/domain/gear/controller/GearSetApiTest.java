package xyz.ncookie.stargazer.domain.gear.controller;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

import com.jayway.jsonpath.JsonPath;

import xyz.ncookie.stargazer.domain.gear.repository.GearSetRepository;
import xyz.ncookie.stargazer.domain.member.entity.Member;
import xyz.ncookie.stargazer.domain.member.repository.MemberRepository;
import xyz.ncookie.stargazer.global.security.jwt.JwtTokenProvider;
import xyz.ncookie.stargazer.support.IntegrationTestSupport;

/**
 * 장비 묶음 API의 응답을 고정한다.
 */
class GearSetApiTest extends IntegrationTestSupport {

	private static final String BASE = "/api/v1/members/me/gear-sets";

	@Autowired
	private MemberRepository memberRepository;

	@Autowired
	private GearSetRepository gearSetRepository;

	@Autowired
	private JwtTokenProvider jwtTokenProvider;

	private Member member;
	private Member stranger;

	@BeforeEach
	void setUp() {
		gearSetRepository.deleteAllInBatch();
		member = memberRepository.save(Member.local("gear@example.com", "password", "장비지기"));
		stranger = memberRepository.save(Member.local("gear-stranger@example.com", "password", "남의 장비"));
	}

	@AfterEach
	void tearDown() {
		gearSetRepository.deleteAllInBatch();
		memberRepository.deleteAllById(java.util.List.of(member.getId(), stranger.getId()));
	}

	@Test
	@DisplayName("로그인하지 않으면 401이다")
	void requiresLogin() {
		assertThat(mvc.get().uri(BASE).exchange()).hasStatus(401);
	}

	@Test
	@DisplayName("만든 묶음을 저장한 순서대로 준다. 앞뒤 공백을 떼고 빈 칸은 null이다")
	void createsAndLists() {
		long first = idOf(create(member, "{ \"name\": \"  S24 Ultra 맨손 \", \"body\": \"Galaxy S24 Ultra\", \"lens\": \" \" }"));
		long second = idOf(create(member,
			"{ \"name\": \"A7M4 + 14mm\", \"body\": \"Sony A7M4\", \"lens\": \"14mm f/1.8\", \"extras\": \"삼각대\" }"));

		assertThat(mvc.get().uri(BASE).header("Authorization", bearer(member)).exchange())
			.hasStatusOk().bodyJson().isStrictlyEqualTo("""
				{
				  "success": true,
				  "status": 200,
				  "message": "요청이 성공적으로 처리되었습니다.",
				  "data": [
				    { "gearSetId": %d, "name": "S24 Ultra 맨손", "body": "Galaxy S24 Ultra", "lens": null, "extras": null },
				    { "gearSetId": %d, "name": "A7M4 + 14mm", "body": "Sony A7M4", "lens": "14mm f/1.8", "extras": "삼각대" }
				  ]
				}
				""".formatted(first, second));
		assertThat(mvc.get().uri(BASE).header("Authorization", bearer(stranger)).exchange())
			.hasStatusOk().bodyJson().extractingPath("$.data").asArray().isEmpty();
	}

	@Test
	@DisplayName("이름이 비었거나 칸이 40자를 넘으면 400이다. 40자는 된다")
	void validatesLength() {
		assertThat(create(member, "{ \"name\": \" \" }")).hasStatus(400);
		assertThat(create(member, "{ \"name\": \"a\", \"extras\": \"" + "가".repeat(41) + "\" }")).hasStatus(400);
		assertThat(create(member, "{ \"name\": \"" + "가".repeat(40) + "\" }")).hasStatusOk();
	}

	@Test
	@DisplayName("한 사람이 20개까지 저장한다")
	void limitsCount() {
		for (int i = 0; i < 20; i++) {
			assertThat(create(member, "{ \"name\": \"묶음 " + i + "\" }")).hasStatusOk();
		}
		assertThat(create(member, "{ \"name\": \"하나 더\" }")).hasStatus(400).bodyJson()
			.extractingPath("$.message").isEqualTo("장비 묶음은 20개까지 저장할 수 있습니다.");
	}

	@Test
	@DisplayName("고치고 지운다. 남의 묶음은 403, 없는 묶음은 404다")
	void updatesAndDeletes() {
		long id = idOf(create(member, "{ \"name\": \"A7M4\" }"));

		assertThat(mvc.put().uri(BASE + "/" + id).header("Authorization", bearer(member))
			.contentType(MediaType.APPLICATION_JSON).content("{ \"name\": \"A7M4 + 20mm\", \"lens\": \"20mm f/1.8\" }")
			.exchange()).hasStatusOk().bodyJson().isLenientlyEqualTo("""
				{ "data": { "gearSetId": %d, "name": "A7M4 + 20mm", "lens": "20mm f/1.8" } }
				""".formatted(id));
		assertThat(mvc.put().uri(BASE + "/" + id).header("Authorization", bearer(stranger))
			.contentType(MediaType.APPLICATION_JSON).content("{ \"name\": \"내 것\" }").exchange()).hasStatus(403);
		assertThat(mvc.delete().uri(BASE + "/" + id).header("Authorization", bearer(stranger)).exchange())
			.hasStatus(403);

		assertThat(mvc.delete().uri(BASE + "/" + id).header("Authorization", bearer(member)).exchange())
			.hasStatusOk();
		assertThat(mvc.delete().uri(BASE + "/" + id).header("Authorization", bearer(member)).exchange())
			.hasStatus(404);
	}

	private MvcTestResult create(Member who, String body) {
		return mvc.post().uri(BASE).header("Authorization", bearer(who))
			.contentType(MediaType.APPLICATION_JSON).content(body).exchange();
	}

	private String bearer(Member who) {
		return "Bearer " + jwtTokenProvider.createAccessToken(who.getId());
	}

	private static long idOf(MvcTestResult result) {
		assertThat(result).hasStatusOk();
		try {
			Number id = JsonPath.read(result.getResponse().getContentAsString(StandardCharsets.UTF_8), "$.data.gearSetId");
			return id.longValue();
		} catch (java.io.UnsupportedEncodingException e) {
			throw new IllegalStateException(e);
		}
	}
}
