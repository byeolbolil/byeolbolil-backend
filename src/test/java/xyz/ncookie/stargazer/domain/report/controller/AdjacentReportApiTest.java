package xyz.ncookie.stargazer.domain.report.controller;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

import com.jayway.jsonpath.JsonPath;

import xyz.ncookie.stargazer.domain.bookmark.repository.BookmarkRepository;
import xyz.ncookie.stargazer.domain.member.entity.Member;
import xyz.ncookie.stargazer.domain.member.repository.MemberRepository;
import xyz.ncookie.stargazer.domain.report.entity.ObservationReport;
import xyz.ncookie.stargazer.domain.report.entity.ReportOutcome;
import xyz.ncookie.stargazer.domain.report.repository.ObservationReportRepository;
import xyz.ncookie.stargazer.domain.spot.entity.ObservationSpot;
import xyz.ncookie.stargazer.domain.spot.repository.ObservationRepository;
import xyz.ncookie.stargazer.global.security.jwt.JwtTokenProvider;
import xyz.ncookie.stargazer.support.IntegrationTestSupport;

/**
 * 명소 바로 옆(300m 안)에 위치를 공개해 남긴 좌표 후기를 그 명소의 후기로 세는지 고정한다
 * (docs/decisions.md 2026-12-03 "명소 바로 옆의 좌표 후기").
 *
 * 지금은 한국 시간 2026-11-28 21:00이다. 1번은 강릉 안반데기(37.62633, 128.73942)이고 첫 서는 자리(주차장)는
 * 거의 같은 곳이다(data.sql). 37.62687은 명소 좌표에서 북쪽으로 약 60m다. 3번 영월 별마로천문대는 체험 시설이다.
 */
class AdjacentReportApiTest extends IntegrationTestSupport {

	private static final double NEAR_LAT = 37.62687;
	private static final double LON = 128.73942;
	private static final long RETIRED_SPOT = 9001;

	@Autowired
	private MemberRepository memberRepository;

	@Autowired
	private BookmarkRepository bookmarkRepository;

	@Autowired
	private ObservationReportRepository reportRepository;

	@Autowired
	private JwtTokenProvider jwtTokenProvider;

	@Autowired
	private ObservationRepository spotRepository;

	@Autowired
	private JdbcTemplate jdbc;

	private Member author;
	private Member visitor;

	@BeforeEach
	void setUp() {
		reportRepository.deleteAllInBatch();
		bookmarkRepository.deleteAllInBatch();
		memberRepository.deleteAllInBatch();
		author = memberRepository.save(Member.local("adjacent@example.com", "password", "별지기"));
		visitor = memberRepository.save(Member.local("adjacent-visitor@example.com", "password", "구경꾼"));
		clock.setTo(Instant.parse("2026-11-28T12:00:00Z"));
	}

	@AfterEach
	void tearDown() {
		reportRepository.deleteAllInBatch();
		jdbc.update("DELETE FROM observation_spot WHERE id = ?", RETIRED_SPOT);
	}

	@Test
	@DisplayName("명소에서 60m에 위치를 공개해 남긴 좌표 후기는 그 명소의 후기 수, here, 지도의 명소 묶음에 든다. 저장된 줄은 그대로다")
	void countsAdjacentReportForSpot() {
		externalApi.photonReverseReturns("reverse-anbandegi-20261125.json");
		long id = idOf(mvc.post().uri("/api/v1/reports").header("Authorization", bearer(author))
			.contentType(MediaType.APPLICATION_JSON).content("""
				{ "latitude": %s, "longitude": %s, "nightDate": "2026-11-27", "outcome": "CLEAR", "locationPublic": true }
				""".formatted(NEAR_LAT, LON)).exchange());

		assertThat(get(null, "/api/v1/spots/1/reports")).hasStatusOk().bodyJson().isLenientlyEqualTo("""
			{ "data": {
			  "spotId": 1, "total": 1, "counts": { "CLEAR": 1, "PARTLY": 0, "CLOUDED": 0, "NO_ACCESS": 0 },
			  "recent": [ { "reportId": %d, "spotId": null, "spotName": null, "nickname": "별지기" } ],
			  "mine": []
			} }
			""".formatted(id));

		MvcTestResult nearby = get(null, "/api/v1/reports/nearby?spotId=1");
		assertThat(nearby).hasStatusOk().bodyJson().isLenientlyEqualTo("""
			{ "data": {
			  "spotId": 1,
			  "here": [ { "reportId": %d, "spotId": null, "spotTitle": null, "areaName": "강릉시 왕산면",
			              "locationPublic": true, "latitude": %s, "longitude": %s, "distanceKm": null } ],
			  "nearby": []
			} }
			""".formatted(id, NEAR_LAT, LON));
		assertThat((List<Object>) JsonPath.read(bodyOf(nearby), "$.data.here")).hasSize(1);

		MvcTestResult map = get(null, "/api/v1/reports/map");
		assertThat(map).hasStatusOk().bodyJson().isStrictlyEqualTo("""
			{ "success": true, "status": 200, "message": "요청이 성공적으로 처리되었습니다.",
			  "data": {
			    "points": [ { "spotId": 1, "spotTitle": "강릉 안반데기", "latitude": 37.62633, "longitude": 128.73942,
			                  "count": 1 } ],
			    "areas": []
			  } }
			""");

		ObservationReport stored = reportRepository.findById(id).orElseThrow();
		assertThat(stored.getSpot()).isNull();
		assertThat(stored.getLatitude()).isEqualTo(NEAR_LAT);
	}

	@Test
	@DisplayName("명소 후기와 바로 옆의 좌표 후기는 늦은 밤부터 함께 늘어놓고, 지도에서는 명소 하나로 함께 센다")
	void mergesWithSpotReports() {
		long spotReport = save(new ObservationReport(visitor, spot1(), LocalDate.parse("2026-11-25"),
			ReportOutcome.CLOUDED, Set.of(), null, clock.instant())).getId();
		long adjacent = save(coordinate(author, NEAR_LAT, LON, true, "2026-11-27")).getId();

		String reports = bodyOf(get(null, "/api/v1/spots/1/reports"));
		assertThat(((Number) JsonPath.read(reports, "$.data.total")).longValue()).isEqualTo(2);
		assertThat((List<Number>) JsonPath.read(reports, "$.data.recent[*].reportId"))
			.extracting(Number::longValue).containsExactly(adjacent, spotReport);

		assertThat(get(null, "/api/v1/reports/map")).bodyJson().isLenientlyEqualTo("""
			{ "data": { "points": [ { "spotId": 1, "count": 2 } ], "areas": [] } }
			""");
		assertThat((List<Object>) JsonPath.read(bodyOf(get(null, "/api/v1/reports/map")), "$.data.points")).hasSize(1);
	}

	@Test
	@DisplayName("작성자에게도 바로 옆의 좌표 후기는 명소의 mine에 들지 않는다. mine은 명소 주소로 고치고 지우는 후기다")
	void notInMine() {
		long adjacent = save(coordinate(author, NEAR_LAT, LON, true, "2026-11-27")).getId();

		assertThat(get(author, "/api/v1/spots/1/reports")).bodyJson().isLenientlyEqualTo("""
			{ "data": { "total": 1, "recent": [ { "reportId": %d } ], "mine": [] } }
			""".formatted(adjacent));
		assertThat(get(author, "/api/v1/reports/nearby?spotId=1")).bodyJson().isLenientlyEqualTo("""
			{ "data": { "here": [ { "reportId": %d, "mine": true, "spotId": null } ] } }
			""".formatted(adjacent));
	}

	@Test
	@DisplayName("위치를 공개하지 않았거나 신고로 위치를 거둔 좌표 후기는 바로 옆이어도 지금처럼 근처 후기다")
	void hiddenLocationStaysNearby() {
		long hidden = save(coordinate(author, NEAR_LAT, LON, false, "2026-11-27")).getId();
		ObservationReport withheld = coordinate(visitor, NEAR_LAT, LON, true, "2026-11-26");
		withheld.withholdLocation();
		long withheldId = save(withheld).getId();

		assertThat(get(null, "/api/v1/spots/1/reports")).bodyJson().isLenientlyEqualTo("""
			{ "data": { "total": 0, "recent": [] } }
			""");
		MvcTestResult nearby = get(null, "/api/v1/reports/nearby?spotId=1");
		assertThat(nearby).bodyJson().isLenientlyEqualTo("""
			{ "data": { "here": [], "nearby": [
			  { "reportId": %d, "latitude": null, "longitude": null },
			  { "reportId": %d, "latitude": null, "longitude": null }
			] } }
			""".formatted(hidden, withheldId));
		MvcTestResult map = get(null, "/api/v1/reports/map");
		assertThat(map).bodyJson().isLenientlyEqualTo("""
			{ "data": { "points": [], "areas": [ { "areaName": "강릉시 왕산면", "count": 2 } ] } }
			""");
		assertThat(bodyOf(nearby) + bodyOf(map)).doesNotContain(String.valueOf(NEAR_LAT));
	}

	@Test
	@DisplayName("300m 밖의 좌표 후기는 지금처럼 근처 후기이고 지도의 좌표 묶음이다")
	void outsideRadius() {
		// 북쪽으로 약 350m
		long far = save(coordinate(author, 37.62948, LON, true, "2026-11-27")).getId();

		assertThat(get(null, "/api/v1/spots/1/reports")).bodyJson().isLenientlyEqualTo("{ \"data\": { \"total\": 0 } }");
		assertThat(get(null, "/api/v1/reports/nearby?spotId=1")).bodyJson().isLenientlyEqualTo("""
			{ "data": { "here": [], "nearby": [ { "reportId": %d } ] } }
			""".formatted(far));
		assertThat(get(null, "/api/v1/reports/map")).bodyJson().isLenientlyEqualTo("""
			{ "data": { "points": [ { "spotId": null, "latitude": 37.62948, "count": 1 } ] } }
			""");
	}

	@Test
	@DisplayName("목록에서 뺀 명소와 체험 시설은 바로 옆의 좌표 후기를 가져가지 않는다")
	void retiredSpotAndFacilityDoNotAttract() {
		jdbc.update("INSERT INTO observation_spot (id, title, address, latitude, longitude, kind, status) "
			+ "VALUES (?, '뺀 명소', '어딘가', 36.5, 127.5, 'OPEN_SITE', 'RETIRED')", RETIRED_SPOT);
		save(coordinate(author, 36.50054, 127.5, true, "2026-11-27"));
		// 별마로천문대(37.19339, 128.49547)에서 북쪽으로 약 60m
		save(coordinate(author, 37.19393, 128.49547, true, "2026-11-26"));

		MvcTestResult map = get(null, "/api/v1/reports/map");
		assertThat(map).bodyJson().isLenientlyEqualTo("""
			{ "data": { "points": [
			  { "spotId": null, "latitude": 36.50054, "count": 1 },
			  { "spotId": null, "latitude": 37.19393, "count": 1 }
			] } }
			""");
		assertThat((List<Object>) JsonPath.read(bodyOf(map), "$.data.points")).hasSize(2);
	}

	// ---- 준비 ----

	private ObservationSpot spot1() {
		return spotRepository.findById(1L).orElseThrow();
	}

	private ObservationReport coordinate(Member who, double latitude, double longitude, boolean locationPublic,
		String night) {
		return ObservationReport.at(who, latitude, longitude, locationPublic, "강릉시 왕산면", LocalDate.parse(night),
			ReportOutcome.CLEAR, Set.of(), null, clock.instant());
	}

	private ObservationReport save(ObservationReport report) {
		return reportRepository.save(report);
	}

	private MvcTestResult get(Member who, String uri) {
		var request = mvc.get().uri(uri);
		if (who != null) {
			request = request.header("Authorization", bearer(who));
		}
		return request.exchange();
	}

	private String bearer(Member who) {
		return "Bearer " + jwtTokenProvider.createAccessToken(who.getId());
	}

	private static long idOf(MvcTestResult result) {
		Number id = JsonPath.read(bodyOf(result), "$.data.reportId");
		return id.longValue();
	}

	private static String bodyOf(MvcTestResult result) {
		try {
			return result.getResponse().getContentAsString(StandardCharsets.UTF_8);
		} catch (java.io.UnsupportedEncodingException e) {
			throw new IllegalStateException(e);
		}
	}
}
