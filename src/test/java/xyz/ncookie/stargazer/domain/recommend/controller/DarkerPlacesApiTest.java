package xyz.ncookie.stargazer.domain.recommend.controller;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

import xyz.ncookie.stargazer.support.IntegrationTestSupport;

/**
 * 더 어두운 가까운 곳. 클래스패스의 실제 하늘 밝기 격자, 접근 격자, 직접 보이는 불빛 격자를 읽으므로 값은 셋 가운데
 * 하나를 다시 만들면 바뀐다. 먼 시내 불빛이 바로 보이는 칸(DIRECT)은 후보에서 빠진다. 예보를 부르지 않으므로 외부 API 대체 응답을 등록하지 않는다. 부르면 테스트가 실패한다.
 */
class DarkerPlacesApiTest extends IntegrationTestSupport {

	@Test
	@DisplayName("서울 한가운데에서 찾으면 구간마다 한 곳씩, 갈수록 멀고 어두운 곳이 나온다")
	void fromSeoul() {
		// 서울시청. 답은 차례로 북한산 자락, 파주, 가평, 화천이다. 50km 구간의 연천 쪽 칸은 시내 불빛이 바로 보여 빠졌다
		MvcTestResult result = darker("37.5665", "126.978");

		assertThat(result).hasStatusOk().bodyJson().isLenientlyEqualTo("""
			{
			  "success": true,
			  "status": 200,
			  "data": {
			    "latitude": 37.5665,
			    "longitude": 126.978,
			    "radiusKm": 100,
			    "skyBrightness": 66.94,
			    "skyClass": "URBAN",
			    "places": [
			      {
			        "latitude": 37.652686,
			        "longitude": 126.962809,
			        "distanceKm": 9.7,
			        "travelMinutes": 13,
			        "withinKm": 10,
			        "skyBrightness": 43.37,
			        "skyClass": "SUBURBAN",
			        "skyRank": 98,
			        "parking": true,
			        "viewpoint": false,
			        "smallRoad": true
			      },
			      { "latitude": 37.77391, "longitude": 126.921175, "distanceKm": 23.6, "withinKm": 25,
			        "skyBrightness": 24.3, "skyClass": "SUBURBAN", "parking": true },
			      { "latitude": 37.812842, "longitude": 127.429118, "distanceKm": 48.2, "withinKm": 50,
			        "skyBrightness": 8.56, "skyClass": "RURAL", "parking": false },
			      { "latitude": 38.231169, "longitude": 127.670687, "distanceKm": 95.7, "travelMinutes": 124,
			        "withinKm": 100, "skyBrightness": 2.42, "skyClass": "RURAL", "skyRank": 14, "parking": true }
			    ]
			  }
			}
			""");
	}

	@Test
	@DisplayName("제주에서 찾으면 길로 이어진 제주 안에서만 나온다")
	void fromJeju() {
		// 제주시청. 100km 안에 남해안의 섬들이 있지만 배를 타야 해서 후보가 아니다
		MvcTestResult result = darker("33.4996", "126.5312");

		assertThat(result).hasStatusOk().bodyJson().isLenientlyEqualTo("""
			{
			  "data": {
			    "skyBrightness": 15.61,
			    "skyClass": "SUBURBAN",
			    "places": [
			      { "latitude": 33.423096, "longitude": 126.495882, "withinKm": 10, "skyBrightness": 8.25 },
			      { "latitude": 33.393669, "longitude": 126.722152, "withinKm": 25, "skyBrightness": 4.41 },
			      { "latitude": 33.372542, "longitude": 126.842757, "withinKm": 50, "skyBrightness": 3.79 }
			    ]
			  }
			}
			""");
	}

	@Test
	@DisplayName("이미 어두운 곳에서 찾으면 뚜렷하게 더 어두운 구간만 나온다")
	void fromDarkPlace() {
		// 강릉 안반데기 멍에전망대 주차장. 50km 안의 답보다 뚜렷하게 어두운 곳이 100km 안에 없다
		MvcTestResult result = darker("37.62633", "128.73942");

		assertThat(result).hasStatusOk().bodyJson().isLenientlyEqualTo("""
			{
			  "data": {
			    "skyBrightness": 3.11,
			    "places": [
			      { "withinKm": 10, "skyBrightness": 2.47, "parking": false, "viewpoint": false, "smallRoad": true },
			      { "withinKm": 25, "skyBrightness": 2.14 },
			      { "withinKm": 50, "skyBrightness": 1.66, "skyClass": "DARK", "skyRank": 3 }
			    ]
			  }
			}
			""");
	}

	@Test
	@DisplayName("범위를 30km로 좁히면 서울에서 30km 안의 계단만 나온다")
	void narrowRadius() {
		MvcTestResult result = mvc.get()
			.uri("/api/v1/recommendations/darker?lat=37.5665&lon=126.978&radiusKm=30").exchange();

		assertThat(result).hasStatusOk().bodyJson().isLenientlyEqualTo(NARROW_SEOUL);
	}

	@Test
	@DisplayName("범위를 200km로 넓히면 100km 너머까지 닿는다")
	void wideRadius() {
		MvcTestResult result = mvc.get()
			.uri("/api/v1/recommendations/darker?lat=37.5665&lon=126.978&radiusKm=200").exchange();

		assertThat(result).hasStatusOk().bodyJson().isLenientlyEqualTo(WIDE_SEOUL);
	}

	@Test
	@DisplayName("범위가 10~200km 밖이면 400이다")
	void radiusOutOfRange() {
		assertThat(mvc.get().uri("/api/v1/recommendations/darker?lat=37.5&lon=127.0&radiusKm=9").exchange())
			.hasStatus(400);
		assertThat(mvc.get().uri("/api/v1/recommendations/darker?lat=37.5&lon=127.0&radiusKm=201").exchange())
			.hasStatus(400);
	}

	@Test
	@DisplayName("둘레에 길이 없는 바다 한가운데에서는 답이 없다")
	void openSea() {
		// 동해 한가운데. 격자 안이지만 5km 안에 길이 없다
		assertThat(darker("37.0", "130.3")).hasStatusOk().bodyJson().isLenientlyEqualTo("""
			{ "data": { "skyClass": "NATURAL", "places": [] } }
			""");
	}

	@Test
	@DisplayName("자료가 있는 범위 밖이면 지원 범위 밖으로 400이다")
	void outsideGrid() {
		assertThat(darker("35.0", "140.0")).hasStatus(400).bodyJson().isLenientlyEqualTo("""
			{ "success": false, "status": 400, "message": "지금은 한국 안의 위치만 볼 수 있어요." }
			""");
	}

	@Test
	@DisplayName("경도가 빠지면 400이다")
	void missingLongitude() {
		assertThat(mvc.get().uri("/api/v1/recommendations/darker?lat=37.5").exchange()).hasStatus(400);
	}

	// 서울시청에서 30km. 3km와 8km 안에는 시내 불빛이 바로 보이지 않으면서 뚜렷하게 어두운 곳이 없어 구간 둘이 빠진다
	private static final String NARROW_SEOUL = """
		{
		  "data": {
		    "radiusKm": 30,
		    "places": [
		      { "latitude": 37.687516, "longitude": 126.912093, "withinKm": 15, "skyBrightness": 36.99 },
		      { "latitude": 37.804183, "longitude": 126.912288, "distanceKm": 27.1, "withinKm": 30,
		        "skyBrightness": 21.43 }
		    ]
		  }
		}
		""";

	// 서울시청에서 200km. 마지막 답은 100km 범위의 답(화천)보다 어두운 강원 북부다
	private static final String WIDE_SEOUL = """
		{
		  "data": {
		    "radiusKm": 200,
		    "places": [
		      { "latitude": 37.718799, "longitude": 126.949105, "withinKm": 20, "skyBrightness": 31.37 },
		      { "latitude": 37.812842, "longitude": 127.429118, "withinKm": 50, "skyBrightness": 8.56 },
		      { "latitude": 38.231169, "longitude": 127.670687, "withinKm": 100, "skyBrightness": 2.42 },
		      { "latitude": 37.86779, "longitude": 128.369124, "distanceKm": 126.9, "travelMinutes": 165,
		        "withinKm": 200, "skyBrightness": 1.69, "skyClass": "DARK", "skyRank": 3 }
		    ]
		  }
		}
		""";

	private MvcTestResult darker(String lat, String lon) {
		return mvc.get().uri("/api/v1/recommendations/darker?lat={lat}&lon={lon}", lat, lon).exchange();
	}
}
