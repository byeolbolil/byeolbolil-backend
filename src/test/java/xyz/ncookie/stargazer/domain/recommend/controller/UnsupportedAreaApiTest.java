package xyz.ncookie.stargazer.domain.recommend.controller;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

import xyz.ncookie.stargazer.domain.bookmark.repository.BookmarkRepository;
import xyz.ncookie.stargazer.domain.member.entity.Member;
import xyz.ncookie.stargazer.domain.member.repository.MemberRepository;
import xyz.ncookie.stargazer.global.security.jwt.JwtTokenProvider;
import xyz.ncookie.stargazer.support.IntegrationTestSupport;

/**
 * 지원 좌표 범위. 하늘 밝기 격자가 덮는 범위(위도 32.904~38.696, 경도 124.504~130.996) 밖의 좌표는
 * 좌표를 받는 API가 같은 400으로 막는다. 출발지(밤 추천, 밤마다 등급)와 천문 현상의 선택 위치는 막지 않고 없는 것으로 본다. 막히는 쪽에서는 예보를 부르지 않으므로 외부 API 대체 응답을 등록하지 않는다.
 * 한 좌표의 하늘 밝기(/sky)는 범위 밖도 세계 자료로 답하므로 여기서 다루지 않는다(SkyApiTest). 경계값은 예보도 세계 자료도
 * 부르지 않는 달력으로 확인한다.
 */
class UnsupportedAreaApiTest extends IntegrationTestSupport {

	private static final String MESSAGE = "지금은 한국 안의 위치만 볼 수 있어요.";

	@Autowired
	private MemberRepository memberRepository;

	@Autowired
	private BookmarkRepository bookmarkRepository;

	@Autowired
	private JwtTokenProvider jwtTokenProvider;

	private Member member;

	@BeforeEach
	void setUp() {
		bookmarkRepository.deleteAllInBatch();
		memberRepository.deleteAllInBatch();
		member = memberRepository.save(Member.local("area@example.com", "password", "범위 확인"));
	}

	@Nested
	@DisplayName("경계값")
	class Boundary {

		@ParameterizedTest(name = "{0}")
		@ValueSource(strings = {
			"lat=38.69&lon=128.0", "lat=32.91&lon=128.0", "lat=36.0&lon=124.51", "lat=36.0&lon=130.99",
			"lat=33.11&lon=126.27", "lat=37.5&lon=130.9"
		})
		@DisplayName("범위 안의 모서리 가까운 좌표는 통과한다 (제주 남쪽, 울릉도 포함)")
		void insideEdges(String query) {
			assertThat(moon(query)).hasStatusOk();
		}

		@ParameterizedTest(name = "{0}")
		@ValueSource(strings = {
			"lat=38.70&lon=128.0", "lat=32.90&lon=128.0", "lat=36.0&lon=124.50", "lat=36.0&lon=131.0",
			"lat=37.24&lon=131.87"
		})
		@DisplayName("모서리를 넘으면 막힌다 (독도는 아직 범위 밖이다)")
		void outsideEdges(String query) {
			assertThat(moon(query)).hasStatus(400).bodyJson().isLenientlyEqualTo(unsupported());
		}

		@Test
		@DisplayName("위도와 경도 자체가 틀리면 원래대로 입력 검증 400이다")
		void invalidCoordinate() {
			MvcTestResult result = moon("lat=91&lon=128.0");

			assertThat(result).hasStatus(400).bodyJson().isLenientlyEqualTo("""
				{ "success": false, "status": 400, "message": "유효성 검사에 실패하였습니다.",
				  "data": { "lat": "위도는 90.0 이하이어야 합니다." } }
				""");
		}
	}

	@Nested
	@DisplayName("좌표를 받는 API")
	class Endpoints {

		private static final String TOKYO = "lat=35.68&lon=139.77";

		@Test
		@DisplayName("달력")
		void moon() {
			assertThat(get("/api/v1/recommendations/moon?" + TOKYO)).hasStatus(400).bodyJson()
				.isLenientlyEqualTo(unsupported());
		}

		@Test
		@DisplayName("한 위치의 이번 주 밤")
		void week() {
			assertThat(get("/api/v1/recommendations/week?" + TOKYO)).hasStatus(400).bodyJson()
				.isLenientlyEqualTo(unsupported());
		}

		@Test
		@DisplayName("천문 현상은 범위 밖 위치를 보내지 않은 것으로 본다")
		void events() {
			// 현상 목록의 마지막 밤(2026-12-14)이 지나면 목록이 비므로 날짜를 고정한다
			clock.setTo(Instant.parse("2026-12-08T08:30:00Z"));
			MvcTestResult abroad = get("/api/v1/recommendations/events?" + TOKYO);
			assertThat(abroad).hasStatusOk();
			// 위치를 정하지 않은 목록에는 이 자리에서 보이는 구간이 없다
			assertThat(abroad).bodyJson().extractingPath("$.data.events[0].event").asMap().doesNotContainKey("visible");
		}

		@Test
		@DisplayName("밤 추천과 밤마다 등급은 범위 밖 출발지를 보내지 않은 것으로 본다")
		void origin() {
			externalApi.openMeteoModelMetaFails();
			externalApi.openMeteoForecastFails();
			externalApi.metNorwayFails();

			MvcTestResult tonight = get("/api/v1/recommendations/tonight?" + TOKYO);
			assertThat(tonight).hasStatusOk();
			assertThat(tonight).bodyJson().extractingPath("$.data.candidateCount").asNumber().isNotEqualTo(0);
			assertThat(get("/api/v1/recommendations/nights?" + TOKYO)).hasStatusOk();
		}

		@Test
		@DisplayName("좌표의 지역 이름")
		void reverse() {
			assertThat(get("/api/v1/geocode/reverse?" + TOKYO)).hasStatus(400).bodyJson()
				.isLenientlyEqualTo(unsupported());
		}

		@Test
		@DisplayName("CUSTOM 북마크는 저장하지 않는다")
		void bookmark() {
			MvcTestResult result = mvc.post().uri("/api/v1/bookmarks")
				.header("Authorization", "Bearer " + jwtTokenProvider.createAccessToken(member.getId()))
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
					{ "type": "CUSTOM", "name": "도쿄 옥상", "latitude": 35.68, "longitude": 139.77, "address": "도쿄" }
					""")
				.exchange();

			assertThat(result).hasStatus(400).bodyJson().isLenientlyEqualTo(unsupported());
			assertThat(bookmarkRepository.count()).isZero();
		}
	}

	private MvcTestResult moon(String query) {
		return get("/api/v1/recommendations/moon?" + query);
	}

	private MvcTestResult get(String uri) {
		return mvc.get().uri(uri).exchange();
	}

	private static String unsupported() {
		return "{ \"success\": false, \"status\": 400, \"message\": \"" + MESSAGE + "\" }";
	}
}
