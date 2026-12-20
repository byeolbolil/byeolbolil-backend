package xyz.ncookie.stargazer.domain.recommend.controller;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

import xyz.ncookie.stargazer.support.IntegrationTestSupport;
import xyz.ncookie.stargazer.support.SkyGridFiles;

/**
 * 한 좌표의 하늘 밝기. 한국 둘레는 클래스패스의 실제 하늘 밝기 격자를 읽으므로 값은 격자를 다시 만들면 바뀐다.
 * 그 밖은 세계 조각을 받으므로 테스트가 만든 작은 조각을 대체 응답으로 준다.
 * 예보는 부르지 않으므로 대체 응답을 등록하지 않는다. 부르면 테스트가 실패한다.
 */
class SkyApiTest extends IntegrationTestSupport {

	@Test
	@DisplayName("어두운 산 위는 시골 하늘이고 둘레가 밝지 않다")
	void darkMountain() {
		// 강릉 안반데기 멍에전망대 주차장
		MvcTestResult result = sky("37.62633", "128.73942");

		assertThat(result).hasStatusOk().bodyJson().isLenientlyEqualTo("""
			{
			  "success": true,
			  "status": 200,
			  "data": {
			    "latitude": 37.62633,
			    "longitude": 128.73942,
			    "skyBrightness": 3.11,
			    "skyClass": "RURAL",
			    "skyRank": 22,
			    "litSurroundings": false,
			    "lightsInView": { "median": 0.14, "max": 0.37, "view": "NONE" },
			    "supported": true
			  }
			}
			""");
		// 남한 안의 순위는 국내 순위라서 나라 이름을 싣지 않는다
		assertThat(result).bodyJson().doesNotHavePath("$.data.skyRankCountry");
	}

	@Test
	@DisplayName("도시 한가운데는 도시 하늘이고 둘레가 밝다")
	void cityCenter() {
		// 서울시청
		MvcTestResult result = sky("37.5665", "126.978");

		assertThat(result).hasStatusOk().bodyJson().isLenientlyEqualTo("""
			{
			  "data": {
			    "skyBrightness": 66.94, "skyClass": "URBAN", "skyRank": 100, "litSurroundings": true,
			    "lightsInView": { "median": 74, "max": 180, "view": "DIRECT" }
			  }
			}
			""");
	}

	@Test
	@DisplayName("칸의 대부분에서는 가려져도 최댓값이 2 이상이면 어떤 자리에서는 불빛이 바로 보인다고 준다")
	void lightsPartlyInView() {
		// 평창 대관령 옛 휴게소와 연천 당포성(data.sql의 좌표). 칸의 값이라 명소의 lights_in_view(0.16, 0.00)와 다르다
		assertThat(sky("37.685416", "128.758621")).hasStatusOk().bodyJson().isLenientlyEqualTo("""
			{ "data": { "lightsInView": { "median": 0.74, "max": 4.69, "view": "PARTIAL" } } }
			""");
		assertThat(sky("38.0275", "127.01278")).hasStatusOk().bodyJson().isLenientlyEqualTo("""
			{ "data": { "lightsInView": { "median": 0.08, "max": 5.9, "view": "PARTIAL" } } }
			""");
	}

	@Test
	@DisplayName("시내 불빛 위의 공원은 칸 전체에서 불빛이 바로 보인다")
	void lightsDirectlyInView() {
		// 서울 낙산공원(data.sql의 좌표). 10 이상은 유효숫자 두 자리로 준다
		assertThat(sky("37.580346", "127.008739")).hasStatusOk().bodyJson().isLenientlyEqualTo("""
			{ "data": { "lightsInView": { "median": 120, "max": 230, "view": "DIRECT" } } }
			""");
	}

	@Test
	@DisplayName("바다는 하늘 밝기만 있고 직접 보이는 불빛은 빠진다")
	void lightsAbsentAtSea() {
		// 동해 한가운데. 한국 격자 안이라 지원 범위다
		assertThat(sky("37.0", "130.3")).hasStatusOk().bodyJson()
			.hasPathSatisfying("$.data.supported", value -> assertThat(value).isEqualTo(true))
			.hasPath("$.data.skyBrightness")
			.doesNotHavePath("$.data.lightsInView");
	}


	@Test
	@DisplayName("자료 범위 안이라도 일본 땅이면 국내 순위 대신 일본 안의 순위를 준다")
	void japanInsideKoreaGrid() {
		// 규슈 기쿠치 북쪽. 한국 격자의 값을 일본의 순위표에 댄다
		assertThat(sky("33.123", "130.772")).hasStatusOk().bodyJson().isLenientlyEqualTo("""
			{ "data": { "skyClass": "RURAL", "skyRank": 71, "skyRankCountry": "일본", "supported": true } }
			""");
		// 직접 보이는 불빛은 남한 땅에만 있다
		assertThat(sky("33.123", "130.772")).bodyJson().doesNotHavePath("$.data.lightsInView");
	}

	@Test
	@DisplayName("한국 격자 밖이면 세계 조각에서 읽고, 그 나라 안의 순위와 함께 지원 범위 밖이라고 알린다")
	void abroad() {
		// 파리는 위도 40~50도, 경도 0~10도 조각에 든다. 모든 칸이 ALR 10^0.5, 둘레 불빛 0.1인 작은 조각이다
		externalApi.skyChunkReturns("N50E000", SkyGridFiles.uniform(50, 0, 5, 2, 2, (short) 500, (short) -1000));

		MvcTestResult result = sky("48.85", "2.35");

		assertThat(result).hasStatusOk().bodyJson().isLenientlyEqualTo("""
			{
			  "success": true,
			  "data": {
			    "latitude": 48.85,
			    "longitude": 2.35,
			    "skyBrightness": 3.16,
			    "skyClass": "RURAL",
			    "skyRank": 90,
			    "skyRankCountry": "프랑스",
			    "litSurroundings": false,
			    "supported": false
			  }
			}
			""");
		assertThat(result).bodyJson().doesNotHavePath("$.data.lightsInView");
		externalApi.verifyAllCalled();
	}

	@Test
	@DisplayName("세계 자료가 있어도 어느 나라 땅도 아닌 바다면 순위를 뺀다")
	void abroadAtSea() {
		// 리옹만 앞바다. 파리와 같은 조각이고 프랑스 해안에서 100km쯤 떨어져 있다
		externalApi.skyChunkReturns("N50E000", SkyGridFiles.uniform(50, 0, 5, 2, 2, (short) 500, (short) -1000));

		assertThat(sky("42.3", "5.0")).hasStatusOk().bodyJson()
			.hasPathSatisfying("$.data.skyBrightness", value -> assertThat(value).asNumber().isEqualTo(3.16))
			.doesNotHavePath("$.data.skyRank")
			.doesNotHavePath("$.data.skyRankCountry");
	}

	@Test
	@DisplayName("세계 자료도 없는 극지방은 400이고 조각을 받으러 가지 않는다")
	void noDataNearPole() {
		// 대체 응답을 등록하지 않았으므로 조각을 받으러 가면 테스트가 실패한다
		assertThat(sky("85.0", "20.0")).hasStatus(400).bodyJson().isLenientlyEqualTo("""
			{ "success": false, "status": 400, "message": "이 위치는 하늘 밝기 자료가 없어요." }
			""");
	}

	@Test
	@DisplayName("저장소에 없는 조각(바다 한가운데)도 자료가 없는 400이다")
	void missingChunk() {
		externalApi.skyChunkMissing("S30W140");

		assertThat(sky("-35.0", "-135.0")).hasStatus(400).bodyJson().isLenientlyEqualTo("""
			{ "success": false, "status": 400, "message": "이 위치는 하늘 밝기 자료가 없어요." }
			""");
	}

	@Test
	@DisplayName("조각을 받지 못하면 503이다")
	void chunkUnavailable() {
		externalApi.skyChunksFail();

		assertThat(sky("35.68", "139.77")).hasStatus(503).bodyJson().isLenientlyEqualTo("""
			{ "success": false, "status": 503, "message": "하늘 밝기를 불러오지 못했어요. 잠시 뒤에 다시 시도해 주세요." }
			""");
	}

	@Test
	@DisplayName("경도가 빠지면 400이다")
	void missingLongitude() {
		MvcTestResult result = mvc.get().uri("/api/v1/recommendations/sky?lat=37.6").exchange();

		assertThat(result).hasStatus(400);
	}

	private MvcTestResult sky(String lat, String lon) {
		return mvc.get().uri("/api/v1/recommendations/sky?lat={lat}&lon={lon}", lat, lon).exchange();
	}
}
