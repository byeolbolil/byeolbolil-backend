package xyz.ncookie.stargazer.domain.report.controller;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

import com.jayway.jsonpath.JsonPath;

import xyz.ncookie.stargazer.domain.bookmark.repository.BookmarkRepository;
import xyz.ncookie.stargazer.domain.member.entity.Member;
import xyz.ncookie.stargazer.domain.member.repository.MemberRepository;
import xyz.ncookie.stargazer.domain.report.repository.ObservationReportRepository;
import xyz.ncookie.stargazer.global.security.jwt.JwtTokenProvider;
import xyz.ncookie.stargazer.support.IntegrationTestSupport;

/**
 * 좌표 후기, 근처 후기, 전국 후기, 지도의 후기 레이어 API의 응답을 고정한다.
 *
 * 지금은 한국 시간 2026-11-28 21:00이라 오늘 밤은 11-28이다. 1번은 강릉 안반데기(37.62633, 128.73942)다(data.sql).
 * 지명 서버의 역지오코딩은 어느 좌표든 안반데기 근처의 응답("강릉시 왕산면")을 돌려준다.
 * 위치를 공개하지 않은 좌표 후기는 0.02도 칸의 가운데를 자리로 삼는다. 예를 들어 (37.505, 128.505)는 (37.51, 128.51)이다.
 */
class PlaceReportApiTest extends IntegrationTestSupport {

	private static final long ANBANDEGI = 1;
	private static final String AREA = "강릉시 왕산면";

	@Autowired
	private MemberRepository memberRepository;

	@Autowired
	private BookmarkRepository bookmarkRepository;

	@Autowired
	private ObservationReportRepository reportRepository;

	@Autowired
	private JwtTokenProvider jwtTokenProvider;

	private Member member;
	private Member stranger;

	@BeforeEach
	void setUp() {
		reportRepository.deleteAllInBatch();
		bookmarkRepository.deleteAllInBatch();
		memberRepository.deleteAllInBatch();
		member = memberRepository.save(Member.local("place@example.com", "password", "별지기"));
		stranger = memberRepository.save(Member.local("place-stranger@example.com", "password", "지나가는 사람"));
		clock.setTo(Instant.parse("2026-11-28T12:00:00Z"));
	}

	@AfterEach
	void tearDown() {
		reportRepository.deleteAllInBatch();
	}

	@Nested
	@DisplayName("POST /api/v1/reports")
	class Create {

		@Test
		@DisplayName("로그인하지 않으면 401이다")
		void requiresLogin() {
			assertThat(mvc.post().uri("/api/v1/reports").contentType(MediaType.APPLICATION_JSON)
				.content(body(37.6227, 128.7392, "2026-11-27", false)).exchange()).hasStatus(401);
		}

		@Test
		@DisplayName("남긴 후기를 돌려준다. 내 후기라 정확한 좌표가 오고, 지역 이름은 역지오코딩으로 채운다. 공개는 기본 끔이다")
		void saves() {
			externalApi.photonReverseReturns("reverse-anbandegi-20261125.json");

			MvcTestResult result = post(member, """
				{ "latitude": 37.6227, "longitude": 128.7392, "nightDate": "2026-11-27",
				  "outcome": "PARTLY", "conditions": ["ICY_ROAD"] }
				""");

			assertThat(result).hasStatusOk().bodyJson().isStrictlyEqualTo("""
				{
				  "success": true,
				  "status": 200,
				  "message": "요청이 성공적으로 처리되었습니다.",
				  "data": {
				    "reportId": %d,
				    "nightDate": "2026-11-27",
				    "createdAt": "2026-11-28T12:00:00Z",
				    "memberId": %d,
				    "nickname": "별지기",
				    "moon": "CRESCENT",
				    "outcome": "PARTLY",
				    "conditions": ["ICY_ROAD"],
				    "text": null,
				    "media": [],
				    "spotId": null,
				    "spotTitle": null,
				    "areaName": "강릉시 왕산면",
				    "locationPublic": false,
				    "latitude": 37.6227,
				    "longitude": 128.7392,
				    "distanceKm": null,
				    "mine": true
				  }
				}
				""".formatted(idOf(result), member.getId()));
		}

		@Test
		@DisplayName("지명 서버가 답하지 않아도 저장하고 지역 이름만 비운다")
		void savesWithoutAreaName() {
			externalApi.photonReverseFails();

			assertThat(post(member, body(37.6227, 128.7392, "2026-11-27", false))).hasStatusOk().bodyJson()
				.isLenientlyEqualTo("""
					{ "data": { "areaName": null, "latitude": 37.6227 } }
					""");
			assertThat(reportRepository.count()).isEqualTo(1);
		}

		@Test
		@DisplayName("같은 밤 1km 안에 다시 남기면 그 후기를 새 자리로 고쳐 쓴다. 1km 밖이나 다른 밤이면 따로 생긴다")
		void samePlace() {
			externalApi.photonReverseReturns("reverse-anbandegi-20261125.json");
			long first = idOf(post(member, body(37.6227, 128.7392, "2026-11-27", false)));

			// 북쪽으로 약 0.8km
			MvcTestResult moved = post(member, body(37.6300, 128.7392, "2026-11-27", true));
			assertThat(moved).hasStatusOk().bodyJson().isLenientlyEqualTo("""
				{ "data": { "reportId": %d, "latitude": 37.63, "locationPublic": true } }
				""".formatted(first));

			// 고쳐 쓴 자리에서 다시 약 1.1km
			long farther = idOf(post(member, body(37.6400, 128.7392, "2026-11-27", false)));
			long otherNight = idOf(post(member, body(37.6300, 128.7392, "2026-11-26", false)));
			long theirs = idOf(post(stranger, body(37.6300, 128.7392, "2026-11-27", false)));

			assertThat(Set.of(first, farther, otherNight, theirs)).hasSize(4);
			assertThat(reportRepository.count()).isEqualTo(4);
		}

		@Test
		@DisplayName("같은 자리의 후기가 동시에 여러 번 와도 모두 200이고 한 줄만 남는다")
		void concurrent() throws Exception {
			externalApi.photonReverseReturns("reverse-anbandegi-20261125.json");
			int requests = 6;
			ExecutorService pool = Executors.newFixedThreadPool(requests);
			CountDownLatch start = new CountDownLatch(1);
			try {
				List<Future<MvcTestResult>> futures = new ArrayList<>();
				for (int i = 0; i < requests; i++) {
					futures.add(pool.submit(() -> {
						start.await();
						return post(member, body(37.6227, 128.7392, "2026-11-27", false));
					}));
				}
				start.countDown();

				Set<Long> ids = new HashSet<>();
				for (Future<MvcTestResult> future : futures) {
					ids.add(idOf(future.get(30, TimeUnit.SECONDS)));
				}
				assertThat(ids).hasSize(1);
				assertThat(reportRepository.count()).isEqualTo(1);
			} finally {
				pool.shutdownNow();
			}
		}

		@Test
		@DisplayName("아직 오지 않은 밤은 400이고, 몇 해 전의 밤은 남길 수 있다")
		void nights() {
			externalApi.photonReverseReturns("reverse-anbandegi-20261125.json");

			assertThat(post(member, body(37.6227, 128.7392, "2026-11-29", false))).hasStatus(400).bodyJson()
				.isLenientlyEqualTo("""
					{ "message": "아직 오지 않은 밤에는 후기를 남길 수 없습니다." }
					""");
			assertThat(post(member, body(37.6227, 128.7392, "2019-08-03", false))).hasStatusOk();
		}

		@Test
		@DisplayName("한국 밖의 좌표는 400이고 지명 서버를 부르지 않는다")
		void outsideKorea() {
			assertThat(post(member, body(0, 0, "2026-11-27", true))).hasStatus(400).bodyJson()
				.isLenientlyEqualTo("""
					{ "message": "지금은 한국 안의 위치만 볼 수 있습니다." }
					""");
			assertThat(post(member, body(48.8584, 2.2945, "2026-11-27", false))).hasStatus(400);
			assertThat(reportRepository.count()).isZero();
		}

		@Test
		@DisplayName("새 좌표 후기는 한국 시간 하루에 10개까지이고 넘으면 429다. 같은 자리를 고쳐 쓰는 것과 다음 날은 된다")
		void dailyLimit() {
			externalApi.photonReverseFails();
			// 0.02도(약 2.2km)씩 떨어뜨려 모두 새 후기로 남긴다
			for (int i = 0; i < 10; i++) {
				assertThat(post(member, body(37.0 + i * 0.02, 128.0, "2026-11-27", false))).hasStatusOk();
			}

			assertThat(post(member, body(37.5, 128.0, "2026-11-27", false))).hasStatus(429).bodyJson()
				.isLenientlyEqualTo("""
					{ "message": "좌표 후기는 하루 10개까지 남길 수 있습니다." }
					""");
			assertThat(post(member, body(37.0, 128.001, "2026-11-27", false))).hasStatusOk();
			assertThat(post(stranger, body(37.5, 128.0, "2026-11-27", false))).hasStatusOk();
			assertThat(reportRepository.count()).isEqualTo(11);

			// 한국 시간 11-29 00:30
			clock.setTo(Instant.parse("2026-11-28T15:30:00Z"));
			assertThat(post(member, body(37.5, 128.0, "2026-11-27", false))).hasStatusOk();
		}

		@Test
		@DisplayName("좌표가 없거나 범위 밖이면 400이다")
		void invalidCoordinates() {
			assertThat(post(member, body(91, 128.7392, "2026-11-27", false))).hasStatus(400);
			assertThat(post(member, """
				{ "longitude": 128.7392, "nightDate": "2026-11-27", "outcome": "CLEAR" }
				""")).hasStatus(400);
		}
	}

	@Nested
	@DisplayName("GET /api/v1/reports/{reportId}")
	class GetOne {

		@Test
		@DisplayName("위치를 공개하지 않은 남의 후기에는 좌표가 없다. 내 후기에는 있다")
		void hidesCoordinates() {
			externalApi.photonReverseReturns("reverse-anbandegi-20261125.json");
			long id = idOf(post(member, body(37.6227, 128.7392, "2026-11-27", false)));

			MvcTestResult anonymous = get(null, "/api/v1/reports/" + id);
			assertThat(anonymous).hasStatusOk().bodyJson().isLenientlyEqualTo("""
				{ "data": { "reportId": %d, "areaName": "강릉시 왕산면", "locationPublic": false,
				            "latitude": null, "longitude": null, "mine": false } }
				""".formatted(id));
			assertNoExactCoordinates(anonymous, "37.6227", "128.7392");

			assertThat(get(stranger, "/api/v1/reports/" + id)).hasStatusOk().bodyJson().isLenientlyEqualTo("""
				{ "data": { "latitude": null, "mine": false } }
				""");
			assertThat(get(member, "/api/v1/reports/" + id)).hasStatusOk().bodyJson().isLenientlyEqualTo("""
				{ "data": { "latitude": 37.6227, "longitude": 128.7392, "mine": true } }
				""");
		}

		@Test
		@DisplayName("위치를 공개한 후기는 누구에게나 좌표가 온다")
		void publicCoordinates() {
			externalApi.photonReverseReturns("reverse-anbandegi-20261125.json");
			long id = idOf(post(member, body(37.6227, 128.7392, "2026-11-27", true)));

			assertThat(get(null, "/api/v1/reports/" + id)).hasStatusOk().bodyJson().isLenientlyEqualTo("""
				{ "data": { "locationPublic": true, "latitude": 37.6227, "longitude": 128.7392 } }
				""");
		}

		@Test
		@DisplayName("명소 후기는 명소 좌표와 이름이 온다")
		void spotReport() {
			long id = idOf(putSpot(stranger, "2026-11-27", "CLEAR"));

			assertThat(get(null, "/api/v1/reports/" + id)).hasStatusOk().bodyJson().isLenientlyEqualTo("""
				{ "data": { "spotId": 1, "spotTitle": "강릉 안반데기", "areaName": null, "locationPublic": true,
				            "latitude": 37.62633, "longitude": 128.73942 } }
				""");
		}

		@Test
		@DisplayName("없는 후기는 404다")
		void unknown() {
			assertThat(get(null, "/api/v1/reports/999999")).hasStatus(404);
		}
	}

	@Nested
	@DisplayName("PUT /api/v1/reports/{reportId}")
	class Update {

		@Test
		@DisplayName("고른 것과 공개 여부를 바꾼다. 공개하면 남에게도 좌표가 보인다")
		void changes() {
			externalApi.photonReverseReturns("reverse-anbandegi-20261125.json");
			long id = idOf(post(member, body(37.6227, 128.7392, "2026-11-27", false)));

			assertThat(put(member, id, """
				{ "outcome": "CLOUDED", "conditions": ["MANY_CARS"], "locationPublic": true }
				""")).hasStatusOk().bodyJson().isLenientlyEqualTo("""
				{ "data": { "reportId": %d, "outcome": "CLOUDED", "conditions": ["MANY_CARS"], "locationPublic": true } }
				""".formatted(id));
			assertThat(get(null, "/api/v1/reports/" + id)).bodyJson().isLenientlyEqualTo("""
				{ "data": { "latitude": 37.6227, "outcome": "CLOUDED" } }
				""");
		}

		@Test
		@DisplayName("공개 여부를 빼면 그대로 둔다")
		void keepsLocationPublic() {
			externalApi.photonReverseReturns("reverse-anbandegi-20261125.json");
			long id = idOf(post(member, body(37.6227, 128.7392, "2026-11-27", true)));

			assertThat(put(member, id, "{ \"outcome\": \"CLEAR\" }")).hasStatusOk().bodyJson()
				.isLenientlyEqualTo("{ \"data\": { \"locationPublic\": true } }");
		}

		@Test
		@DisplayName("자리를 옮기면 지역 이름을 새로 찾는다")
		void moves() {
			externalApi.photonReverseFails();
			long id = idOf(post(member, body(37.6227, 128.7392, "2026-11-27", false)));
			externalApi.reset();
			externalApi.photonReverseReturns("reverse-anbandegi-20261125.json");

			assertThat(put(member, id, """
				{ "outcome": "CLEAR", "latitude": 37.5, "longitude": 128.5 }
				""")).hasStatusOk().bodyJson().isLenientlyEqualTo("""
				{ "data": { "latitude": 37.5, "longitude": 128.5, "areaName": "강릉시 왕산면" } }
				""");
		}

		@Test
		@DisplayName("한국 밖으로 옮기면 400이고 자리는 그대로다")
		void movesOutsideKorea() {
			externalApi.photonReverseReturns("reverse-anbandegi-20261125.json");
			long id = idOf(post(member, body(37.6227, 128.7392, "2026-11-27", false)));

			assertThat(put(member, id, """
				{ "outcome": "CLEAR", "latitude": 35.6762, "longitude": 139.6503 }
				""")).hasStatus(400);
			assertThat(get(member, "/api/v1/reports/" + id)).bodyJson()
				.isLenientlyEqualTo("{ \"data\": { \"latitude\": 37.6227 } }");
		}

		@Test
		@DisplayName("저장할 때 찾지 못한 지역 이름은 고칠 때 다시 찾는다")
		void fillsAreaName() {
			externalApi.photonReverseFails();
			long id = idOf(post(member, body(37.6227, 128.7392, "2026-11-27", false)));
			externalApi.reset();
			externalApi.photonReverseReturns("reverse-anbandegi-20261125.json");

			assertThat(put(member, id, "{ \"outcome\": \"CLEAR\" }")).hasStatusOk().bodyJson()
				.isLenientlyEqualTo("{ \"data\": { \"areaName\": \"강릉시 왕산면\", \"latitude\": 37.6227 } }");
		}

		@Test
		@DisplayName("명소 후기는 고른 것과 글만 고치고, 위치나 공개 여부를 보내면 400이다")
		void spotReport() {
			long id = idOf(putSpot(member, "2026-11-27", "CLEAR"));

			assertThat(put(member, id, "{ \"outcome\": \"PARTLY\" }")).hasStatusOk().bodyJson()
				.isLenientlyEqualTo("{ \"data\": { \"outcome\": \"PARTLY\", \"spotId\": 1, \"latitude\": 37.62633 } }");
			assertThat(put(member, id, "{ \"outcome\": \"PARTLY\", \"latitude\": 37.5, \"longitude\": 128.5 }"))
				.hasStatus(400).bodyJson().isLenientlyEqualTo("""
					{ "message": "명소 후기의 위치는 바꿀 수 없습니다." }
					""");
			assertThat(put(member, id, "{ \"outcome\": \"PARTLY\", \"locationPublic\": true }")).hasStatus(400);
		}

		@Test
		@DisplayName("위도만 보내면 400, 남의 후기는 403, 없는 후기는 404, 로그인하지 않으면 401이다")
		void errors() {
			externalApi.photonReverseReturns("reverse-anbandegi-20261125.json");
			long id = idOf(post(member, body(37.6227, 128.7392, "2026-11-27", false)));

			assertThat(put(member, id, "{ \"outcome\": \"CLEAR\", \"latitude\": 37.5 }")).hasStatus(400);
			assertThat(put(stranger, id, "{ \"outcome\": \"CLEAR\" }")).hasStatus(403).bodyJson()
				.isLenientlyEqualTo("{ \"message\": \"다른 사람의 후기입니다.\" }");
			assertThat(put(member, 999999, "{ \"outcome\": \"CLEAR\" }")).hasStatus(404);
			assertThat(mvc.put().uri("/api/v1/reports/" + id).contentType(MediaType.APPLICATION_JSON)
				.content("{ \"outcome\": \"CLEAR\" }").exchange()).hasStatus(401);
		}
	}

	@Nested
	@DisplayName("DELETE /api/v1/reports/{reportId}")
	class Delete {

		@Test
		@DisplayName("내 좌표 후기와 명소 후기를 지운다. 남의 후기는 403이다")
		void deletes() {
			externalApi.photonReverseReturns("reverse-anbandegi-20261125.json");
			long coordinate = idOf(post(member, body(37.6227, 128.7392, "2026-11-27", false)));
			long spot = idOf(putSpot(member, "2026-11-27", "CLEAR"));

			assertThat(delete(stranger, coordinate)).hasStatus(403);
			assertThat(delete(member, coordinate)).hasStatusOk();
			assertThat(delete(member, spot)).hasStatusOk();
			assertThat(delete(member, coordinate)).hasStatus(404);
			assertThat(reportRepository.count()).isZero();
		}
	}

	@Nested
	@DisplayName("GET /api/v1/reports/nearby")
	class Nearby {

		@Test
		@DisplayName("반경과 거리는 남에게 보이는 자리로 잰다. 공개하지 않은 후기는 칸의 가운데에서 재고 좌표를 싣지 않는다")
		void byCoordinate() {
			externalApi.photonReverseReturns("reverse-anbandegi-20261125.json");
			// 정확히는 중심에서 0.7km지만 칸의 가운데(37.51, 128.51)에서 재면 1.4km라 2km로 나간다
			long hiddenNear = idOf(post(member, body(37.505, 128.505, "2026-11-27", false)));
			// 북쪽으로 4.9km. 공개했으므로 반경 안이다
			long publicEdge = idOf(post(member, body(37.544, 128.5, "2026-11-26", true)));
			// 같은 자리지만 공개하지 않아 칸의 가운데(37.55, 128.51)가 5.6km라 반경 밖이다
			post(member, body(37.544, 128.5, "2026-11-25", false));
			// 11km
			post(member, body(37.6, 128.5, "2026-11-24", true));

			MvcTestResult result = get(null, "/api/v1/reports/nearby?lat=37.5&lon=128.5");

			assertThat(result).hasStatusOk().bodyJson().isLenientlyEqualTo("""
				{ "data": {
				  "latitude": 37.5, "longitude": 128.5, "radiusKm": 5, "spotId": null, "here": [],
				  "nearby": [
				    { "reportId": %d, "nightDate": "2026-11-27", "areaName": "강릉시 왕산면", "locationPublic": false,
				      "latitude": null, "longitude": null, "distanceKm": 2, "mine": false },
				    { "reportId": %d, "nightDate": "2026-11-26", "locationPublic": true,
				      "latitude": 37.544, "longitude": 128.5, "distanceKm": 5 }
				  ],
				  "page": 0, "hasNext": false
				} }
				""".formatted(hiddenNear, publicEdge));
			assertThat((List<Object>) JsonPath.read(bodyOf(result), "$.data.nearby")).hasSize(2);
			assertNoExactCoordinates(result, "37.505", "128.505");

			assertThat((List<Object>) JsonPath.read(bodyOf(get(null, "/api/v1/reports/nearby?lat=37.5&lon=128.5&radiusKm=6")),
				"$.data.nearby")).hasSize(3);
		}

		@Test
		@DisplayName("로그인하면 내 후기는 mine이 참이고 정확한 좌표가 온다")
		void mine() {
			externalApi.photonReverseReturns("reverse-anbandegi-20261125.json");
			post(member, body(37.505, 128.505, "2026-11-27", false));

			assertThat(get(member, "/api/v1/reports/nearby?lat=37.5&lon=128.5")).hasStatusOk().bodyJson()
				.isLenientlyEqualTo("""
					{ "data": { "nearby": [ { "mine": true, "latitude": 37.505, "longitude": 128.505, "distanceKm": 2 } ] } }
					""");
		}

		@Test
		@DisplayName("명소를 중심으로 물으면 그 명소의 후기는 here에, 다른 자리의 후기는 nearby에 나눠 온다")
		void bySpot() {
			externalApi.photonReverseReturns("reverse-anbandegi-20261125.json");
			long spotReport = idOf(putSpot(stranger, "2026-11-27", "CLEAR"));
			// 명소에서 북쪽으로 약 2.1km
			long coordinate = idOf(post(member, body(37.645, 128.73942, "2026-11-27", true)));
			// 육백마지기(2번)는 30km쯤 떨어져 있다
			mvc.put().uri("/api/v1/spots/2/reports/2026-11-27").header("Authorization", bearer(member))
				.contentType(MediaType.APPLICATION_JSON).content("{ \"outcome\": \"CLEAR\" }").exchange();

			assertThat(get(null, "/api/v1/reports/nearby?spotId=1")).hasStatusOk().bodyJson().isStrictlyEqualTo("""
				{
				  "success": true,
				  "status": 200,
				  "message": "요청이 성공적으로 처리되었습니다.",
				  "data": {
				    "latitude": 37.62633,
				    "longitude": 128.73942,
				    "radiusKm": 5,
				    "spotId": 1,
				    "here": [
				      { "reportId": %d, "nightDate": "2026-11-27", "createdAt": "2026-11-28T12:00:00Z",
				        "memberId": %d, "nickname": "지나가는 사람", "moon": "CRESCENT",
				        "outcome": "CLEAR", "conditions": [], "text": null, "media": [],
				        "spotId": 1, "spotTitle": "강릉 안반데기", "areaName": null, "locationPublic": true,
				        "latitude": 37.62633, "longitude": 128.73942, "distanceKm": null, "mine": false }
				    ],
				    "nearby": [
				      { "reportId": %d, "nightDate": "2026-11-27", "createdAt": "2026-11-28T12:00:00Z",
				        "memberId": %d, "nickname": "별지기", "moon": "CRESCENT",
				        "outcome": "CLEAR", "conditions": [], "text": null, "media": [],
				        "spotId": null, "spotTitle": null, "areaName": "강릉시 왕산면", "locationPublic": true,
				        "latitude": 37.645, "longitude": 128.73942, "distanceKm": 3, "mine": false }
				    ],
				    "page": 0,
				    "hasNext": false
				  }
				}
				""".formatted(spotReport, stranger.getId(), coordinate, member.getId()));
		}

		@Test
		@DisplayName("한 쪽에 20개이고 다음 쪽이 있으면 hasNext가 참이다")
		void paging() {
			externalApi.photonReverseReturns("reverse-anbandegi-20261125.json");
			LocalDate night = LocalDate.of(2026, 11, 28);
			// 하루 상한(10개)에 걸리지 않게 하루씩 지나며 남긴다
			for (int i = 0; i < 21; i++) {
				clock.setTo(Instant.parse("2026-11-28T12:00:00Z").plus(Duration.ofDays(i)));
				assertThat(post(member, body(37.505, 128.505, night.minusDays(i).toString(), false))).hasStatusOk();
			}

			String first = bodyOf(get(null, "/api/v1/reports/nearby?lat=37.5&lon=128.5"));
			assertThat((List<Object>) JsonPath.read(first, "$.data.nearby")).hasSize(20);
			assertThat((Boolean) JsonPath.read(first, "$.data.hasNext")).isTrue();
			assertThat((String) JsonPath.read(first, "$.data.nearby[0].nightDate")).isEqualTo("2026-11-28");

			String second = bodyOf(get(null, "/api/v1/reports/nearby?lat=37.5&lon=128.5&page=1"));
			assertThat((List<String>) JsonPath.read(second, "$.data.nearby[*].nightDate")).containsExactly("2026-11-08");
			assertThat((Boolean) JsonPath.read(second, "$.data.hasNext")).isFalse();
		}

		@Test
		@DisplayName("중심이 없으면 400, 반경이 30km를 넘으면 400, 없는 명소는 404다")
		void errors() {
			assertThat(get(null, "/api/v1/reports/nearby")).hasStatus(400).bodyJson().isLenientlyEqualTo("""
				{ "message": "spotId나 lat, lon 가운데 하나로 중심을 정해 주세요." }
				""");
			assertThat(get(null, "/api/v1/reports/nearby?lat=37.5")).hasStatus(400);
			assertThat(get(null, "/api/v1/reports/nearby?lat=37.5&lon=128.5&radiusKm=31")).hasStatus(400);
			assertThat(get(null, "/api/v1/reports/nearby?lat=37.5&lon=128.5&page=-1")).hasStatus(400);
			assertThat(get(null, "/api/v1/reports/nearby?spotId=9999")).hasStatus(404);
		}
	}

	@Nested
	@DisplayName("GET /api/v1/reports/recent")
	class Recent {

		@Test
		@DisplayName("전국의 후기를 최근에 올라온 것부터 준다. 다녀온 밤의 순서가 아니다")
		void newestFirst() {
			externalApi.photonReverseReturns("reverse-anbandegi-20261125.json");
			long first = idOf(post(member, body(37.505, 128.505, "2026-11-27", false)));
			clock.setTo(Instant.parse("2026-11-28T12:01:00Z"));
			long second = idOf(post(stranger, body(35.1, 129.0, "2026-10-01", true)));
			clock.setTo(Instant.parse("2026-11-28T12:02:00Z"));
			long third = idOf(putSpot(member, "2026-11-20", "CLOUDED"));

			MvcTestResult result = get(null, "/api/v1/reports/recent");

			assertThat(result).hasStatusOk().bodyJson().isLenientlyEqualTo("""
				{ "data": { "page": 0, "hasNext": false, "reports": [
				  { "reportId": %d, "spotId": 1, "distanceKm": null },
				  { "reportId": %d, "latitude": 35.1, "longitude": 129.0 },
				  { "reportId": %d, "latitude": null, "longitude": null }
				] } }
				""".formatted(third, second, first));
			assertThat((List<Long>) JsonPath.read(bodyOf(result), "$.data.reports[*].reportId")).hasSize(3);
			assertNoExactCoordinates(result, "37.505", "128.505");
		}

		@Test
		@DisplayName("한 쪽에 20개다")
		void paging() {
			externalApi.photonReverseReturns("reverse-anbandegi-20261125.json");
			LocalDate night = LocalDate.of(2026, 11, 28);
			// 하루 상한(10개)에 걸리지 않게 하루씩 지나며 남긴다
			for (int i = 0; i < 21; i++) {
				clock.setTo(Instant.parse("2026-11-28T12:00:00Z").plus(Duration.ofDays(i)));
				post(member, body(37.505, 128.505, night.minusDays(i).toString(), false));
			}

			String first = bodyOf(get(null, "/api/v1/reports/recent"));
			assertThat((List<Object>) JsonPath.read(first, "$.data.reports")).hasSize(20);
			assertThat((Boolean) JsonPath.read(first, "$.data.hasNext")).isTrue();

			String second = bodyOf(get(null, "/api/v1/reports/recent?page=1"));
			assertThat((List<String>) JsonPath.read(second, "$.data.reports[*].nightDate")).containsExactly("2026-11-28");
			assertThat((Boolean) JsonPath.read(second, "$.data.hasNext")).isFalse();
			assertThat(get(null, "/api/v1/reports/recent?page=-1")).hasStatus(400);
		}

		@Test
		@DisplayName("후기마다 작성자의 회원 번호와 달이 온다. 달은 그 사람이 다녀온 밤의 수로 정한다")
		void authorMoon() {
			externalApi.photonReverseReturns("reverse-anbandegi-20261125.json");
			// 별지기는 다섯 밤을 다녀와 반달이고, 지나가는 사람은 한 밤이라 초승달이다
			for (int i = 0; i < 5; i++) {
				post(member, body(37.505, 128.505, LocalDate.of(2026, 11, 27).minusDays(i).toString(), false));
			}
			clock.setTo(Instant.parse("2026-11-28T12:01:00Z"));
			long strangers = idOf(post(stranger, body(35.1, 129.0, "2026-11-27", true)));

			String recent = bodyOf(get(null, "/api/v1/reports/recent"));
			assertThat((List<Object>) JsonPath.read(recent, "$.data.reports")).hasSize(6);
			assertThat(((Number) JsonPath.read(recent, "$.data.reports[0].reportId")).longValue()).isEqualTo(strangers);
			assertThat(((Number) JsonPath.read(recent, "$.data.reports[0].memberId")).longValue())
				.isEqualTo(stranger.getId());
			assertThat((String) JsonPath.read(recent, "$.data.reports[0].moon")).isEqualTo("CRESCENT");
			assertThat((List<Number>) JsonPath.read(recent, "$.data.reports[1:].memberId"))
				.extracting(Number::longValue).containsOnly(member.getId());
			assertThat((List<String>) JsonPath.read(recent, "$.data.reports[1:].moon")).containsOnly("HALF");

			String nearby = bodyOf(get(null, "/api/v1/reports/nearby?lat=37.5&lon=128.5"));
			assertThat((List<String>) JsonPath.read(nearby, "$.data.nearby[*].moon")).hasSize(5).containsOnly("HALF");
			assertThat(get(null, "/api/v1/reports/" + strangers)).bodyJson().isLenientlyEqualTo("""
				{ "data": { "memberId": %d, "moon": "CRESCENT" } }
				""".formatted(stranger.getId()));
		}
	}

	@Nested
	@DisplayName("GET /api/v1/reports/map")
	class MapLayer {

		@Test
		@DisplayName("명소 후기는 명소마다, 공개한 좌표 후기는 좌표마다, 공개하지 않은 후기는 이름과 0.1도 칸이 같은 지역마다 센다")
		void layers() {
			externalApi.photonReverseFails();
			post(member, body(37.405, 128.405, "2026-11-27", false));
			externalApi.reset();
			externalApi.photonReverseReturns("reverse-anbandegi-20261125.json");

			putSpot(member, "2026-11-27", "CLEAR");
			putSpot(stranger, "2026-11-27", "CLOUDED");
			post(member, body(37.645, 128.73942, "2026-11-26", true));
			post(member, body(37.6227, 128.7392, "2026-11-25", false));
			post(stranger, body(37.6427, 128.7392, "2026-11-25", false));
			// 지명 서버가 같은 이름을 주지만 30km 떨어진 곳이라 따로 센다
			post(stranger, body(37.505, 128.505, "2026-11-25", false));

			MvcTestResult result = get(null, "/api/v1/reports/map");

			assertThat(result).hasStatusOk().bodyJson().isLenientlyEqualTo("""
				{ "data": {
				  "points": [
				    { "spotId": 1, "spotTitle": "강릉 안반데기", "latitude": 37.62633, "longitude": 128.73942, "count": 2 },
				    { "spotId": null, "spotTitle": null, "latitude": 37.645, "longitude": 128.73942, "count": 1 }
				  ],
				  "areas": [
				    { "areaName": "강릉시 왕산면", "latitude": 37.64, "longitude": 128.73, "count": 2 },
				    { "areaName": "강릉시 왕산면", "latitude": 37.51, "longitude": 128.51, "count": 1 },
				    { "areaName": null, "latitude": 37.41, "longitude": 128.41, "count": 1 }
				  ]
				} }
				""");
			assertThat((List<Object>) JsonPath.read(bodyOf(result), "$.data.points")).hasSize(2);
			assertThat((List<Object>) JsonPath.read(bodyOf(result), "$.data.areas")).hasSize(3);
			assertNoExactCoordinates(result, "37.6227", "128.7392", "37.6427", "37.505", "37.405");
		}

		@Test
		@DisplayName("후기가 없으면 둘 다 비어 있다")
		void empty() {
			assertThat(get(null, "/api/v1/reports/map")).hasStatusOk().bodyJson().isStrictlyEqualTo("""
				{ "success": true, "status": 200, "message": "요청이 성공적으로 처리되었습니다.",
				  "data": { "points": [], "areas": [] } }
				""");
		}
	}

	// ---- 준비 ----

	private static String body(double latitude, double longitude, String night, boolean locationPublic) {
		return """
			{ "latitude": %s, "longitude": %s, "nightDate": "%s", "outcome": "CLEAR", "locationPublic": %s }
			""".formatted(latitude, longitude, night, locationPublic);
	}

	private MvcTestResult post(Member who, String body) {
		return mvc.post().uri("/api/v1/reports").header("Authorization", bearer(who))
			.contentType(MediaType.APPLICATION_JSON).content(body).exchange();
	}

	private MvcTestResult put(Member who, long reportId, String body) {
		return mvc.put().uri("/api/v1/reports/" + reportId).header("Authorization", bearer(who))
			.contentType(MediaType.APPLICATION_JSON).content(body).exchange();
	}

	private MvcTestResult delete(Member who, long reportId) {
		return mvc.delete().uri("/api/v1/reports/" + reportId).header("Authorization", bearer(who)).exchange();
	}

	private MvcTestResult putSpot(Member who, String night, String outcome) {
		return mvc.put().uri("/api/v1/spots/" + ANBANDEGI + "/reports/" + night).header("Authorization", bearer(who))
			.contentType(MediaType.APPLICATION_JSON).content("{ \"outcome\": \"" + outcome + "\" }").exchange();
	}

	private MvcTestResult get(Member who, String uri) {
		var request = mvc.get().uri(uri);
		if (who != null) {
			request = request.header("Authorization", bearer(who));
		}
		return request.exchange();
	}

	/** 공개하지 않은 좌표가 응답의 어디에도 없는지. 숫자를 글자로 찾는다 */
	private static void assertNoExactCoordinates(MvcTestResult result, String... values) {
		String body = bodyOf(result);
		for (String value : values) {
			assertThat(body).doesNotContain(value);
		}
	}

	private String bearer(Member who) {
		return "Bearer " + jwtTokenProvider.createAccessToken(who.getId());
	}

	private static long idOf(MvcTestResult result) {
		Number id = JsonPath.read(bodyOf(result), "$.data.reportId");
		return id.longValue();
	}

	private static String bodyOf(MvcTestResult result) {
		assertThat(result).hasStatusOk();
		try {
			return result.getResponse().getContentAsString(StandardCharsets.UTF_8);
		} catch (java.io.UnsupportedEncodingException e) {
			throw new IllegalStateException(e);
		}
	}
}
