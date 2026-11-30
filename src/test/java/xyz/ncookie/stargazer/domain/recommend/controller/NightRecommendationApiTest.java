package xyz.ncookie.stargazer.domain.recommend.controller;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

import com.jayway.jsonpath.JsonPath;

import xyz.ncookie.stargazer.domain.bookmark.entity.Bookmark;
import xyz.ncookie.stargazer.domain.bookmark.entity.BookmarkType;
import xyz.ncookie.stargazer.domain.bookmark.repository.BookmarkRepository;
import xyz.ncookie.stargazer.domain.member.entity.Member;
import xyz.ncookie.stargazer.domain.member.repository.MemberRepository;
import xyz.ncookie.stargazer.domain.spot.entity.ObservationSpot;
import xyz.ncookie.stargazer.domain.spot.entity.SpotKind;
import xyz.ncookie.stargazer.domain.spot.repository.ObservationRepository;
import xyz.ncookie.stargazer.global.security.jwt.JwtTokenProvider;
import xyz.ncookie.stargazer.support.IntegrationTestSupport;
import xyz.ncookie.stargazer.support.OpenMeteoNight;

/**
 * 목업의 세 시나리오(좋은 밤, 보름달 밤, 전국 흐림)를 고정 데이터로 재현한다. 로드맵 3단계의 끝나는 조건이다.
 *
 * 구름 값은 목업(docs/mockup/index.html의 PLACES)에서 가져왔다. 명소 여섯 곳은 data.sql에 있는 실제 관측지이고 좌표도
 * data.sql의 것이다. 내 장소 세 곳은 테스트가 북마크로 넣는다. 그 밖의 관측지는 밤새 흐린 날씨를 받는다.
 * 2026-11-25에 명소를 다시 고르면서 좌표가 관측 지점으로 옮겨졌고, 체험 시설이 된 중미산천문대 자리에 벗고개가 들어왔다.
 * 벗고개는 같은 날 양동면 금왕리의 터널로 다시 옮겼다. 처음에 서종면의 같은 이름 고개로 잘못 옮겼기 때문이다.
 *
 * 달은 실제 날짜로 정한다. 2026-11-09는 삭, 2026-11-24는 망이다(USNO, https://aa.usno.navy.mil/data/MoonPhases).
 * 출발지는 목업과 같은 서울 마포다.
 */
class NightRecommendationApiTest extends IntegrationTestSupport {

	private static final LocalDate NEW_MOON_NIGHT = LocalDate.of(2026, 11, 9);
	private static final LocalDate FULL_MOON_NIGHT = LocalDate.of(2026, 11, 24);

	private static final String ORIGIN_LAT = "37.55";
	private static final String ORIGIN_LON = "126.91";

	/**
	 * 이름, 위도, 경도, 저녁 6시 칸부터의 구름. 불빛 조건은 앱에 실린 격자와 data.sql의 값 그대로다.
	 * 하늘 밝기는 영양 1.5, 만항재와 안반데기 3.2, 보현산과 조경철천문대 4.1, 벗고개 6.5쯤이다.
	 */
	private record Place(String name, double lat, double lon, int[] clouds) {}

	private static final List<Place> SPOTS = List.of(
		new Place("화천 조경철천문대", 38.11869, 127.43406, new int[] {5, 5, 10, 10, 15, 10, 20, 25, 35, 45, 55, 60, 70}),
		new Place("함백산 만항재", 37.14863, 128.90208, new int[] {80, 70, 60, 40, 20, 10, 5, 5, 5, 0, 0, 5, 10}),
		new Place("강릉 안반데기", 37.62633, 128.73942, new int[] {20, 15, 10, 25, 60, 80, 80, 70, 40, 20, 10, 10, 15}),
		new Place("영양 반딧불이생태공원", 36.83047, 129.26906, new int[] {10, 5, 5, 0, 0, 5, 10, 10, 20, 40, 60, 70, 70}),
		new Place("양평 벗고개", 37.503, 127.7308, new int[] {40, 30, 20, 20, 25, 40, 60, 70, 80, 80, 90, 90, 90}),
		new Place("영천 보현산", 36.16667, 128.98058, new int[] {90, 90, 90, 85, 80, 85, 90, 90, 95, 95, 90, 90, 90})
	);

	private static final List<Place> MY_PLACES = List.of(
		new Place("호명호수", 37.73, 127.48, new int[] {10, 10, 15, 20, 25, 35, 50, 60, 70, 80, 80, 85, 90}),
		new Place("우리집 옥상", 37.55, 126.91, new int[] {5, 5, 5, 10, 10, 10, 15, 15, 20, 20, 20, 20, 25}),
		new Place("신두리 해안사구", 36.84, 126.20, new int[] {60, 70, 80, 90, 90, 90, 80, 70, 50, 25, 20, 10, 10})
	);

	@Autowired
	private MemberRepository memberRepository;

	@Autowired
	private BookmarkRepository bookmarkRepository;

	@Autowired
	private ObservationRepository observationRepository;

	@Autowired
	private JwtTokenProvider jwtTokenProvider;

	private Member member;

	@BeforeEach
	void setUp() {
		bookmarkRepository.deleteAllInBatch();
		memberRepository.deleteAllInBatch();

		member = memberRepository.save(Member.local("stargazer@example.com", "password", "별지기"));
		for (Place place : MY_PLACES) {
			bookmarkRepository.save(Bookmark.builder()
				.member(member)
				.type(BookmarkType.CUSTOM)
				.customName(place.name())
				.latitude(place.lat())
				.longitude(place.lon())
				.address("테스트 주소")
				.build());
		}
	}

	@Nested
	@DisplayName("좋은 밤: 달이 없고 곳곳이 맑다")
	class GoodNight {

		@BeforeEach
		void given() {
			clock.setTo(Instant.parse("2026-11-09T08:30:00Z")); // 한국 시간 오후 5시 30분
			stubWeather(NEW_MOON_NIGHT, false);
		}

		@Test
		@DisplayName("초저녁부터 일곱 시간 맑은 조경철천문대는 꼭 가볼 만한 곳으로 나온다")
		void strongPlace() {
			MvcTestResult result = tonight(true);

			assertThat(result).hasStatusOk().bodyJson().extractingPath("$.data.date").isEqualTo("2026-11-09");

			Map<String, Object> place = placeNamed(bodyOf(result), "화천 조경철천문대");
			assertThat(place)
				.containsEntry("type", "SPOT")
				.containsEntry("level", "STRONG")
				.containsEntry("pattern", "CLEAR_EARLY")
				.containsEntry("skyClass", "RURAL")
				.containsEntry("forecastSource", "OPEN_METEO")
				.containsEntry("notes", List.of());
			assertThat((Double) place.get("skyBrightness")).isBetween(3.5, 4.7);
			assertThat(place).doesNotContainKey("bortleClass");
			assertThat(place.get("bestWindow")).isEqualTo(Map.of(
				"start", "2026-11-09T19:00:00+09:00",
				"end", "2026-11-10T02:00:00+09:00",
				"hours", 7));
		}

		@Test
		@DisplayName("꼭 가볼 만한 곳 여섯, 가볼 만한 곳 하나, 잠깐 볼 수 있는 곳 하나 순으로 나온다")
		void order() {
			// 이동 시간은 순서에 넣지 않는다. 4시간 50분 거리인 영양이 하늘이 가장 어둡고(하늘 밝기 1.5) 구름도 적어서
			// 맨 앞이고, 같은 등급 안에서는 추천 시간의 하늘이 좋은 순서다.
			String body = bodyOf(tonight(true));

			List<String> names = JsonPath.read(body, "$.data.places[0:8].name");
			List<String> levels = JsonPath.read(body, "$.data.places[0:8].level");

			assertThat(names).containsExactly(
				"영양 반딧불이생태공원",
				"화천 조경철천문대",
				"함백산 만항재",
				"호명호수",
				"양평 벗고개",
				"강릉 안반데기",
				"신두리 해안사구",
				"우리집 옥상"
			);
			assertThat(levels).containsExactly("STRONG", "STRONG", "STRONG", "STRONG", "STRONG", "STRONG", "GOOD", "MAYBE");
		}

		@Test
		@DisplayName("장소마다 밤의 모양이 다르게 나온다")
		void patterns() {
			String body = bodyOf(tonight(true));

			assertThat(placeNamed(body, "함백산 만항재")).containsEntry("pattern", "CLEARS_LATE");
			assertThat(placeNamed(body, "강릉 안반데기")).containsEntry("pattern", "CLEARS_AGAIN");
			assertThat(placeNamed(body, "영양 반딧불이생태공원")).containsEntry("pattern", "CLEAR_EARLY");
			assertThat(placeNamed(body, "우리집 옥상")).containsEntry("pattern", "CLEAR_ALL_NIGHT");
			assertThat(placeNamed(body, "영천 보현산"))
				.containsEntry("pattern", "CLOUDY_ALL_NIGHT")
				.containsEntry("level", "NO")
				.doesNotContainKey("bestWindow");
		}

		@Test
		@DisplayName("새벽에야 개는 곳과 도심에는 주의 사항이 붙는다")
		void notes() {
			String body = bodyOf(tonight(true));

			assertThat(placeNamed(body, "신두리 해안사구")).containsEntry("notes", List.of("CLEARS_LATE"));
			assertThat(placeNamed(body, "우리집 옥상")).containsEntry("notes", List.of("CITY_LIGHTS"));
		}

		@Test
		@DisplayName("출발지를 보내면 직선거리와 이동 시간 추정이 실린다")
		void travel() {
			String body = bodyOf(tonight(true));

			Map<String, Object> home = placeNamed(body, "우리집 옥상");
			assertThat(home.get("travel")).isEqualTo(Map.of("distanceKm", 0.0, "minutes", 0));

			// 서울 마포에서 화천 조경철천문대 주차장까지 직선으로 약 78km, 1.3배를 시속 60km로 가면 1시간 42분쯤이다.
			@SuppressWarnings("unchecked")
			Map<String, Object> travel = (Map<String, Object>) placeNamed(body, "화천 조경철천문대").get("travel");
			assertThat((Double) travel.get("distanceKm")).isBetween(77.0, 79.0);
			assertThat((Integer) travel.get("minutes")).isBetween(100, 104);
		}

		@Test
		@DisplayName("밤의 시간 칸마다 구름, 맑음 여부, 점수가 실린다")
		void hours() {
			String body = bodyOf(tonight(true));

			List<Map<String, Object>> hours = JsonPath.read(body, "$.data.places[?(@.name == '화천 조경철천문대')].hours[*]");

			assertThat(hours).hasSize(13);
			assertThat(hours.get(0))
				.containsEntry("time", "2026-11-09T18:00:00+09:00")
				.containsEntry("dark", false)
				.containsEntry("clear", false)
				.containsEntry("score", 0);
			// 구름 5%, 광해 3등급, 달 없음: 100 × 0.95 × 0.875 = 83
			assertThat(hours.get(1))
				.containsEntry("time", "2026-11-09T19:00:00+09:00")
				.containsEntry("dark", true)
				.containsEntry("clear", true)
				.containsEntry("cloudCover", 5)
				.containsEntry("moonUp", false)
				.containsEntry("score", 67);
		}

		@Test
		@DisplayName("로그인하지 않으면 기본 추천 명소만 나온다")
		void anonymous() {
			String body = bodyOf(tonight(false));

			List<String> types = JsonPath.read(body, "$.data.places[*].type");
			int spotCount = (int) observationRepository.findAll().stream().filter(ObservationSpot::isRecommendable).count();

			assertThat(types).hasSize(spotCount).containsOnly("SPOT");
			assertThat((Integer) JsonPath.read(body, "$.data.candidateCount")).isEqualTo(spotCount);
			// 하늘이 가장 어둡고 구름도 적은 영양이 맨 앞이다.
			assertThat((String) JsonPath.read(body, "$.data.places[0].name")).isEqualTo("영양 반딧불이생태공원");
		}

		@Test
		@DisplayName("장소마다 국내 순위로 나눈 하늘의 세 단계가 실린다. 직접 보이는 불빛이 많은 성흥산성은 한 단계 내려간다")
		void skyGrade() {
			String body = bodyOf(tonight(true));

			// 국내 순위 2
			assertThat(placeNamed(body, "영양 반딧불이생태공원")).containsEntry("skyGrade", "DARKEST");
			// 국내 순위 37
			assertThat(placeNamed(body, "화천 조경철천문대")).containsEntry("skyGrade", "DARKER");
			// 국내 순위 56에 직접 보이는 불빛이 2.36이다. 맨 아래라 더 내려가지 않는다
			assertThat(placeNamed(body, "부여 성흥산성")).containsEntry("skyGrade", "OTHER");
			// 국내 순위 28인데 직접 보이는 불빛이 3.08이라 한 단계 내려간다
			assertThat(placeNamed(body, "철원 백마고지 전적지"))
				.containsEntry("skyRank", 28)
				.containsEntry("skyGrade", "OTHER");
			// 서울 도심의 북마크
			assertThat(placeNamed(body, "우리집 옥상")).containsEntry("skyGrade", "OTHER");
		}

		@Test
		@DisplayName("명소에는 지형 너머로 직접 보이는 불빛의 값이 실려 있다. 좌표가 대략인 곳은 비어 있다")
		void lightsInViewOfSpots() {
			Map<String, Double> lightsInView = new java.util.HashMap<>();
			for (ObservationSpot spot : observationRepository.findAll()) {
				lightsInView.put(spot.getTitle(), spot.getLightsInView());
			}

			assertThat(lightsInView.get("부여 성흥산성")).isEqualTo(2.36);
			assertThat(lightsInView.get("제천 덕주산성")).isEqualTo(0.16);
			assertThat(lightsInView.get("고성 미시령 옛길")).isNull();
			assertThat(lightsInView.get("영월 별마로천문대")).isNull();
		}

		@Test
		@DisplayName("천문대와 과학관은 기본 후보가 아니다. 직접 저장했을 때만 내 장소로 평가한다")
		void facilitiesAreNotCandidates() {
			ObservationSpot facility = spotNamed("양평 중미산천문대");
			assertThat(facility.getKind()).isEqualTo(SpotKind.FACILITY);

			String before = bodyOf(tonight(true));
			assertThat((List<String>) JsonPath.read(before, "$.data.places[*].name")).doesNotContain("양평 중미산천문대");

			bookmarkRepository.save(Bookmark.builder().member(member).type(BookmarkType.SPOT).spot(facility).build());

			assertThat(placeNamed(bodyOf(tonight(true)), "양평 중미산천문대"))
				.containsEntry("type", "BOOKMARK")
				.containsEntry("spotId", facility.getId().intValue());
		}

		@Test
		@DisplayName("명소에는 관측 지점, 소개, 가는 법, 주의 사항, 참고 링크, 영상이 실리고 직접 찍은 내 장소에는 없다")
		void placeGuide() {
			String body = bodyOf(tonight(true));

			Map<String, Object> spot = placeNamed(body, "강릉 안반데기");
			assertThat(spot).containsEntry("viewpoint", "멍에전망대 주차장");
			assertThat((String) spot.get("description")).contains("고랭지 배추밭");
			assertThat((String) spot.get("guide")).contains("주차장");
			assertThat((String) spot.get("caution")).contains("농로");

			List<String> linkTitles = JsonPath.read(body, "$.data.places[?(@.name == '강릉 안반데기')].links[*].title");
			assertThat(linkTitles).hasSize(2).first().asString().contains("은하수");
			List<String> linkImages = JsonPath.read(body, "$.data.places[?(@.name == '강릉 안반데기')].links[*].imageUrl");
			assertThat(linkImages).hasSize(2).allSatisfy(image -> assertThat(image).startsWith("https://"));

			List<Map<String, Object>> videos = JsonPath.read(body, "$.data.places[?(@.name == '강릉 안반데기')].videos[*]");
			assertThat(videos).hasSize(4);
			assertThat(videos.get(3))
				.containsEntry("title", "4K) 안반데기 3월 은하수 타임랩스")
				.containsEntry("channel", "Han")
				.containsEntry("url", "https://www.youtube.com/watch?v=xEfv8BDCpgw")
				.containsEntry("thumbnailUrl", "https://i.ytimg.com/vi/xEfv8BDCpgw/mqdefault.jpg")
				.containsEntry("shortForm", false);

			assertThat(placeNamed(body, "호명호수"))
				.doesNotContainKeys("viewpoint", "description", "guide", "caution", "links", "videos", "amenities");
		}

		@Test
		@DisplayName("detail=false면 명소 소개를 빼고 관측 지점과 그 밤의 평가는 그대로 싣는다")
		void withoutDetail() {
			String full = bodyOf(tonight(true));
			String brief = bodyOf(mvc.get().uri("/api/v1/recommendations/tonight")
				.param("lat", ORIGIN_LAT)
				.param("lon", ORIGIN_LON)
				.param("detail", "false")
				.header("Authorization", bearer())
				.exchange());

			Map<String, Object> spot = placeNamed(brief, "강릉 안반데기");
			assertThat(spot)
				.containsEntry("viewpoint", "멍에전망대 주차장")
				.doesNotContainKeys("description", "guide", "caution", "links", "points", "videos", "amenities");

			Map<String, Object> fullSpot = placeNamed(full, "강릉 안반데기");
			for (String key : List.of("level", "pattern", "notes", "bestWindow", "travel", "skyGrade", "moon", "hours")) {
				assertThat(spot.get(key)).as(key).isEqualTo(fullSpot.get(key));
			}
			List<String> fullOrder = JsonPath.read(full, "$.data.places[*].name");
			List<String> briefOrder = JsonPath.read(brief, "$.data.places[*].name");
			assertThat(briefOrder).isEqualTo(fullOrder);
		}

		@Test
		@DisplayName("명소에는 확인한 편의 정보가 실리고, 확인하지 못한 항목은 빠진다")
		void placeAmenities() {
			String body = bodyOf(tonight(true));

			List<Map<String, Object>> amenities =
				JsonPath.read(body, "$.data.places[?(@.name == '강릉 안반데기')].amenities");
			assertThat(amenities).hasSize(1);
			assertThat(amenities.get(0))
				.containsEntry("restroom", "AVAILABLE")
				.containsEntry("parking", "멍에전망대 주차장, 무료")
				.containsEntry("overnight", "NO_CAMPING_COOKING")
				.containsEntry("checkedOn", "2026-11-25");
		}

		@Test
		@DisplayName("이동 시간 한도를 여유보다 많이 넘는 곳은 빠지고, 몇 곳이 빠졌는지 알려 준다")
		void maxTravel() {
			MvcTestResult result = mvc.get().uri("/api/v1/recommendations/tonight")
				.header("Authorization", bearer())
				.param("lat", ORIGIN_LAT).param("lon", ORIGIN_LON)
				.param("maxTravelMinutes", "120")
				.exchange();
			String body = bodyOf(result);

			List<String> names = JsonPath.read(body, "$.data.places[*].name");
			List<Integer> minutes = JsonPath.read(body, "$.data.places[*].travel.minutes");

			assertThat(names).contains("화천 조경철천문대", "호명호수").doesNotContain("영양 반딧불이생태공원", "함백산 만항재");
			// 한도의 6분의 1(20분)까지는 넘어도 남는다. 131분 거리의 곳이 들어 있다
			assertThat(minutes).allSatisfy(m -> assertThat(m).isLessThanOrEqualTo(140)).contains(131);
			assertThat((Integer) JsonPath.read(body, "$.data.excludedByTravelCount")).isPositive();
			assertThat((Integer) JsonPath.read(body, "$.data.criteria.maxTravelMinutes")).isEqualTo(120);
		}

		@Test
		@DisplayName("기준 시간을 5시간으로 올리면 네 시간 맑은 곳은 가볼 만해요로 내려간다")
		void customMinClearHours() {
			MvcTestResult result = mvc.get().uri("/api/v1/recommendations/tonight")
				.header("Authorization", bearer())
				.param("minClearHours", "5")
				.exchange();
			String body = bodyOf(result);

			assertThat(placeNamed(body, "호명호수")).containsEntry("level", "GOOD");
			assertThat(placeNamed(body, "화천 조경철천문대")).containsEntry("level", "STRONG");
			assertThat((Integer) JsonPath.read(body, "$.data.criteria.minClearHours")).isEqualTo(5);
		}

		@Test
		@DisplayName("내 장소로 저장한 명소는 내 장소로 한 번만 나온다")
		void bookmarkedSpotAppearsOnce() {
			ObservationSpot anbandegi = spotNamed("강릉 안반데기");
			bookmarkRepository.save(Bookmark.builder().member(member).type(BookmarkType.SPOT).spot(anbandegi).build());

			String body = bodyOf(tonight(true));

			List<Map<String, Object>> matches = JsonPath.read(body, "$.data.places[?(@.name == '강릉 안반데기')]");
			assertThat(matches).hasSize(1);
			assertThat(matches.get(0))
				.containsEntry("type", "BOOKMARK")
				.containsEntry("spotId", anbandegi.getId().intValue());
		}
	}

	@Nested
	@DisplayName("보름달 밤: 같은 구름에 보름달이 밤새 떠 있다")
	class FullMoonNight {

		@BeforeEach
		void given() {
			clock.setTo(Instant.parse("2026-11-24T08:30:00Z"));
			stubWeather(FULL_MOON_NIGHT, false);
		}

		@Test
		@DisplayName("맑은 곳도 한 단계씩 내려가고 달이 밝다는 주의가 붙는다")
		void loweredByMoon() {
			String body = bodyOf(tonight(true));

			assertThat((String) JsonPath.read(body, "$.data.date")).isEqualTo("2026-11-24");
			assertThat(placeNamed(body, "화천 조경철천문대"))
				.containsEntry("level", "GOOD")
				.containsEntry("notes", List.of("BRIGHT_MOON"));
			assertThat(placeNamed(body, "신두리 해안사구"))
				.containsEntry("level", "MAYBE")
				.containsEntry("notes", List.of("CLEARS_LATE", "BRIGHT_MOON"));
			assertThat(placeNamed(body, "우리집 옥상"))
				.containsEntry("level", "MAYBE")
				.containsEntry("notes", List.of("BRIGHT_MOON", "CITY_LIGHTS"));
		}

		@Test
		@DisplayName("꼭 가볼 만한 곳은 하나도 없다")
		void noStrong() {
			String body = bodyOf(tonight(true));

			List<String> levels = JsonPath.read(body, "$.data.places[*].level");

			assertThat(levels).doesNotContain("STRONG");
			assertThat(levels.get(0)).isEqualTo("GOOD");
		}

		@Test
		@DisplayName("달 밝기와 달이 떠 있는지가 응답에 실리고, 시간별 점수도 달만큼 낮아진다")
		void moonInResponse() {
			String body = bodyOf(tonight(true));

			Map<String, Object> place = placeNamed(body, "화천 조경철천문대");
			assertThat((Double) place.get("moonBrightness")).isGreaterThan(0.75);

			// 망의 밤이라 달이 다 차 있고, 저녁에 떠서 다음 날 아침에 진다
			@SuppressWarnings("unchecked")
			Map<String, Object> moon = (Map<String, Object>) place.get("moon");
			assertThat((Double) moon.get("illuminatedFraction")).isGreaterThan(0.99);
			assertThat(moon.get("waxing")).isInstanceOf(Boolean.class);
			assertThat((String) moon.get("rise")).matches("2026-11-24T1[678]:[0-9]{2}:00[+]09:00");
			assertThat((String) moon.get("set")).matches("2026-11-25T0[678]:[0-9]{2}:00[+]09:00");

			List<Map<String, Object>> hours = JsonPath.read(body, "$.data.places[?(@.name == '화천 조경철천문대')].hours[*]");
			assertThat(hours.get(1)).containsEntry("moonUp", true);
			// 달이 없던 밤에는 67점이던 칸이다.
			assertThat((Integer) hours.get(1).get("score")).isBetween(46, 53);
		}
	}

	@Nested
	@DisplayName("전국 흐림: 어디도 맑지 않다")
	class CloudyEverywhere {

		@BeforeEach
		void given() {
			clock.setTo(Instant.parse("2026-11-09T08:30:00Z"));
			stubWeather(NEW_MOON_NIGHT, true);
		}

		@Test
		@DisplayName("모든 장소가 오늘은 쉬어가요이고 추천 시간대가 없다")
		void everyPlaceIsNo() {
			String body = bodyOf(tonight(true));

			List<String> levels = JsonPath.read(body, "$.data.places[*].level");
			List<String> patterns = JsonPath.read(body, "$.data.places[*].pattern");
			List<Object> windows = JsonPath.read(body, "$.data.places[*].bestWindow");

			assertThat(levels).isNotEmpty().containsOnly("NO");
			assertThat(patterns).containsOnly("CLOUDY_ALL_NIGHT");
			assertThat(windows).isEmpty();
		}

		@Test
		@DisplayName("그래도 장소 목록은 가까운 순으로 돌려준다")
		void stillListsPlacesNearestFirst() {
			String body = bodyOf(tonight(true));

			List<Integer> minutes = JsonPath.read(body, "$.data.places[*].travel.minutes");

			assertThat(minutes).isSorted();
			assertThat((String) JsonPath.read(body, "$.data.places[0].name")).isEqualTo("우리집 옥상");
		}
	}

	@Nested
	@DisplayName("겨울 통제: 길이 막힌 명소는 그 기간의 밤에 추천하지 않는다")
	class WinterClosure {

		private static final LocalDate DECEMBER_NIGHT = LocalDate.of(2026, 12, 10);

		@BeforeEach
		void given() {
			clock.setTo(Instant.parse("2026-12-10T08:30:00Z")); // 한국 시간 오후 5시 30분
			stubWeather(DECEMBER_NIGHT, true);
		}

		@Test
		@DisplayName("통제 기간이면 후보에서 빠지고 후보 수에서도 빠진다")
		void closedSpotsAreNotCandidates() {
			String body = bodyOf(tonight(false));

			List<String> names = JsonPath.read(body, "$.data.places[*].name");
			long open = observationRepository.findAll().stream()
				.filter(ObservationSpot::isRecommendable)
				.filter(spot -> spot.getClosedFrom() == null || DECEMBER_NIGHT.isBefore(spot.getClosedFrom())
					|| DECEMBER_NIGHT.isAfter(spot.getClosedUntil()))
				.count();

			assertThat(names)
				.doesNotContain("평창 육백마지기", "남원 정령치휴게소", "무주 적상산 전망대")
				.contains("강릉 안반데기", "영광 내산서원");
			assertThat((Integer) JsonPath.read(body, "$.data.candidateCount")).isEqualTo((int) open);
			assertThat(names).hasSize((int) open);
		}

		@Test
		@DisplayName("길이 막힌 명소는 closedPlaces로 따로 오고, 올겨울 공지를 찾은 곳에만 공지가 실린다")
		void closedPlacesComeSeparately() {
			String body = bodyOf(tonight(false));

			List<String> closedNames = JsonPath.read(body, "$.data.closedPlaces[*].name");
			assertThat(closedNames)
				.containsExactlyInAnyOrder("평창 육백마지기", "남원 정령치휴게소", "무주 적상산 전망대");

			Map<String, Object> jeongnyeongchi = closedNamed(body, "남원 정령치휴게소");
			assertThat(jeongnyeongchi)
				.containsEntry("closedFrom", "2026-11-19")
				.containsEntry("closedUntil", "2027-03-31")
				.containsKeys("spotId", "latitude", "longitude", "travel");
			assertThat((Map<String, Object>) jeongnyeongchi.get("notice"))
				.containsEntry("url", "https://m.knps.or.kr/main/ctrlDtl.do?rstId=0002");
			assertThat(closedNamed(body, "평창 육백마지기")).containsKey("notice");
			// 적상산은 올겨울 공지를 찾지 못해 예년 날짜로 잡았다
			assertThat(closedNamed(body, "무주 적상산 전망대")).doesNotContainKey("notice");
		}

		@Test
		@DisplayName("이동 시간 한도를 넘는 막힌 명소는 closedPlaces에서도 빠진다")
		void closedPlacesRespectTravelLimit() {
			String body = bodyOf(mvc.get().uri("/api/v1/recommendations/tonight")
				.param("lat", ORIGIN_LAT)
				.param("lon", ORIGIN_LON)
				.param("maxTravelMinutes", "150")
				.exchange());

			// 서울에서 평창 육백마지기는 세 시간 안쪽이고 남원 정령치는 그보다 멀다
			List<String> closedNames = JsonPath.read(body, "$.data.closedPlaces[*].name");
			assertThat(closedNames).doesNotContain("남원 정령치휴게소");
		}

		@SuppressWarnings("unchecked")
		private Map<String, Object> closedNamed(String body, String name) {
			List<Map<String, Object>> found = JsonPath.read(body, "$.data.closedPlaces[?(@.name == '" + name + "')]");
			assertThat(found).hasSize(1);
			return found.get(0);
		}

		@Test
		@DisplayName("명소에는 올겨울의 통제 기간이 실려 있다")
		void closedPeriodsOfSpots() {
			ObservationSpot yukbaek = spotNamed("평창 육백마지기");
			ObservationSpot anbandegi = spotNamed("강릉 안반데기");

			assertThat(yukbaek.getClosedFrom()).isEqualTo(LocalDate.of(2026, 11, 30));
			assertThat(yukbaek.getClosedUntil()).isEqualTo(LocalDate.of(2027, 4, 1));
			assertThat(anbandegi.getClosedFrom()).isNull();
			assertThat(anbandegi.getClosedUntil()).isNull();
		}

		private ObservationSpot spotNamed(String title) {
			return observationRepository.findAll().stream()
				.filter(spot -> title.equals(spot.getTitle()))
				.findFirst()
				.orElseThrow();
		}
	}

	@Nested
	@DisplayName("통제가 시작되기 전의 밤")
	class BeforeClosure {

		@Test
		@DisplayName("통제 전날 밤까지는 후보로 나온다")
		void stillCandidateTheNightBefore() {
			clock.setTo(Instant.parse("2026-11-29T08:30:00Z")); // 육백마지기는 11월 30일부터 닫는다
			stubWeather(LocalDate.of(2026, 11, 29), true);

			List<String> names = JsonPath.read(bodyOf(tonight(false)), "$.data.places[*].name");

			assertThat(names).contains("평창 육백마지기").doesNotContain("남원 정령치휴게소");
			assertThat((List<String>) JsonPath.read(bodyOf(tonight(false)), "$.data.closedPlaces[*].name"))
				.contains("남원 정령치휴게소").doesNotContain("평창 육백마지기");
		}
	}

	@Nested
	@DisplayName("날짜와 요청 검증")
	class DatesAndValidation {

		@BeforeEach
		void given() {
			clock.setTo(Instant.parse("2026-11-09T08:30:00Z"));
		}

		@Test
		@DisplayName("날짜를 지정하면 그 날짜에 시작하는 밤을 평가한다")
		void byDate() {
			externalApi.openMeteoModelMetaReturns("meta-ecmwf-ifs-20261123.json");
			externalApi.openMeteoForecastReturnsBodyForOthers(OpenMeteoNight.uniform(LocalDate.of(2026, 11, 11), 0));

			MvcTestResult result = mvc.get().uri("/api/v1/recommendations/nights/2026-11-11").exchange();
			String body = bodyOf(result);

			assertThat((String) JsonPath.read(body, "$.data.date")).isEqualTo("2026-11-11");
			assertThat((String) JsonPath.read(body, "$.data.places[0].hours[0].time")).startsWith("2026-11-11T18:00");
			assertThat((String) JsonPath.read(body, "$.data.places[0].pattern")).isEqualTo("CLEAR_ALL_NIGHT");
		}

		@Test
		@DisplayName("새벽 4시 전에는 지난 저녁에 시작한 밤이 오늘 밤이다")
		void beforeFourIsStillLastNight() {
			clock.setTo(Instant.parse("2026-11-09T18:30:00Z")); // 한국 시간 10일 새벽 3시 30분
			externalApi.openMeteoModelMetaReturns("meta-ecmwf-ifs-20261123.json");
			externalApi.openMeteoForecastReturnsBodyForOthers(OpenMeteoNight.uniform(NEW_MOON_NIGHT, 0));

			String body = bodyOf(mvc.get().uri("/api/v1/recommendations/tonight").exchange());

			assertThat((String) JsonPath.read(body, "$.data.date")).isEqualTo("2026-11-09");
			// 이미 지난 시간은 빠지고 새벽 3시 칸부터 남는다.
			assertThat((String) JsonPath.read(body, "$.data.places[0].hours[0].time")).isEqualTo("2026-11-10T03:00:00+09:00");
		}

		@Test
		@DisplayName("지난 날짜나 7일 뒤의 날짜는 400이다")
		void dateOutOfRange() {
			assertThat(mvc.get().uri("/api/v1/recommendations/nights/2026-11-08").exchange())
				.hasStatus(400).bodyJson()
				.extractingPath("$.message").isEqualTo("오늘 밤부터 7일 안의 날짜만 볼 수 있습니다.");
			assertThat(mvc.get().uri("/api/v1/recommendations/nights/2026-11-16").exchange()).hasStatus(400);
		}

		@Test
		@DisplayName("날짜 형식이 틀리면 400이다")
		void malformedDate() {
			assertThat(mvc.get().uri("/api/v1/recommendations/nights/tomorrow").exchange())
				.hasStatus(400).bodyJson()
				.extractingPath("$.data.date").isEqualTo("입력 형식이 올바르지 않습니다.");
		}

		@Test
		@DisplayName("출발지는 위도와 경도를 함께 보내야 한다")
		void originNeedsBoth() {
			MvcTestResult result = mvc.get().uri("/api/v1/recommendations/tonight").param("lat", ORIGIN_LAT).exchange();

			assertThat(result).hasStatus(400).bodyJson()
				.extractingPath("$.data.originComplete").isEqualTo("출발지는 위도와 경도를 함께 보내야 합니다.");
		}

		@Test
		@DisplayName("예보를 어디서도 받지 못하면 오류가 아니라 빈 목록을 주고, 평가한 장소가 0곳이라고 알린다")
		void noForecastAnywhere() {
			externalApi.openMeteoModelMetaFails();
			externalApi.openMeteoForecastFails();
			externalApi.metNorwayFails();

			String body = bodyOf(mvc.get().uri("/api/v1/recommendations/tonight").exchange());

			assertThat((Integer) JsonPath.read(body, "$.data.evaluatedCount")).isZero();
			assertThat((Integer) JsonPath.read(body, "$.data.candidateCount")).isPositive();
			assertThat((List<?>) JsonPath.read(body, "$.data.places")).isEmpty();
		}
	}

	// ---- 준비 ----

	private ObservationSpot spotNamed(String title) {
		return observationRepository.findAll().stream()
			.filter(spot -> spot.getTitle().equals(title))
			.findFirst().orElseThrow();
	}

	private static List<Place> allPlaces() {
		return java.util.stream.Stream.concat(SPOTS.stream(), MY_PLACES.stream()).toList();
	}

	/**
	 * 아홉 곳에는 목업의 구름을, 나머지 명소에는 밤새 흐린 날씨를 준다. cloudyEverywhere면 아홉 곳도 흐리다.
	 */
	private void stubWeather(LocalDate date, boolean cloudyEverywhere) {
		externalApi.openMeteoModelMetaReturns("meta-ecmwf-ifs-20261123.json");
		if (!cloudyEverywhere) {
			for (Place place : allPlaces()) {
				externalApi.openMeteoForecastReturnsBodyFor(
					place.lat(), place.lon(), OpenMeteoNight.body(date, place.clouds(), 60));
			}
		}
		externalApi.openMeteoForecastReturnsBodyForOthers(OpenMeteoNight.uniform(date, 95));
	}

	private MvcTestResult tonight(boolean loggedIn) {
		var request = mvc.get().uri("/api/v1/recommendations/tonight")
			.param("lat", ORIGIN_LAT)
			.param("lon", ORIGIN_LON);
		if (loggedIn) {
			request = request.header("Authorization", bearer());
		}
		return request.exchange();
	}

	private String bearer() {
		return "Bearer " + jwtTokenProvider.createAccessToken(member.getId());
	}

	private static String bodyOf(MvcTestResult result) {
		assertThat(result).hasStatusOk();
		try {
			return result.getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
		} catch (java.io.UnsupportedEncodingException e) {
			throw new IllegalStateException(e);
		}
	}

	private static Map<String, Object> placeNamed(String body, String name) {
		List<Map<String, Object>> matches = JsonPath.read(body, "$.data.places[?(@.name == '" + name + "')]");
		assertThat(matches).as("장소 %s", name).hasSize(1);
		return matches.get(0);
	}
}
