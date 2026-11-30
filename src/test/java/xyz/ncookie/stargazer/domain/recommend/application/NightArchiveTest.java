package xyz.ncookie.stargazer.domain.recommend.application;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.RedisCallback;
import org.springframework.jdbc.core.JdbcTemplate;

import xyz.ncookie.stargazer.domain.bookmark.repository.BookmarkRepository;
import xyz.ncookie.stargazer.domain.member.entity.Member;
import xyz.ncookie.stargazer.domain.member.repository.MemberRepository;
import xyz.ncookie.stargazer.domain.recommend.entity.NightArchive;
import xyz.ncookie.stargazer.domain.recommend.model.NightPattern;
import xyz.ncookie.stargazer.domain.recommend.model.RecommendationLevel;
import xyz.ncookie.stargazer.domain.recommend.repository.NightArchiveRepository;
import xyz.ncookie.stargazer.domain.report.entity.ObservationReport;
import xyz.ncookie.stargazer.domain.report.entity.ReportCondition;
import xyz.ncookie.stargazer.domain.report.entity.ReportOutcome;
import xyz.ncookie.stargazer.domain.report.repository.ObservationReportRepository;
import xyz.ncookie.stargazer.domain.spot.domain.ObservationSpotDomainService;
import xyz.ncookie.stargazer.domain.spot.entity.ObservationSpot;
import xyz.ncookie.stargazer.domain.spot.repository.ObservationRepository;
import xyz.ncookie.stargazer.support.IntegrationTestSupport;
import xyz.ncookie.stargazer.support.OpenMeteoNight;

/**
 * 매일 저녁의 밤 평가 기록. 지금은 한국 시간 2026-11-09 18:00이고 그 밤은 삭이라 달이 등급을 낮추지 않는다.
 */
class NightArchiveTest extends IntegrationTestSupport {

	private static final LocalDate NIGHT = LocalDate.of(2026, 11, 9);

	/**
	 * docs/SCORING.md "후기와 그 밤의 평가"에 적은 쿼리. 문서의 쿼리가 실제 테이블에서 도는지 여기서 확인한다.
	 * 문서를 고치면 이 문자열도 같이 고친다.
	 */
	private static final String REPORTS_WITH_ARCHIVE = """
		SELECT r.night_date, s.title, r.outcome, r.conditions,
		       a.level, a.pattern, a.best_start, a.best_end, a.forecast_issued_at, a.closed
		FROM observation_report r
		JOIN observation_spot s ON s.id = r.spot_id
		JOIN night_archive a ON a.spot_id = r.spot_id AND a.night_date = r.night_date
		ORDER BY r.night_date DESC, s.title
		""";

	@Autowired
	private NightArchiveApplicationService nightArchiveApplicationService;

	@Autowired
	private NightArchiveRepository nightArchiveRepository;

	@Autowired
	private ObservationSpotDomainService observationSpotDomainService;

	@Autowired
	private ObservationRepository observationRepository;

	@Autowired
	private ObservationReportRepository reportRepository;

	@Autowired
	private BookmarkRepository bookmarkRepository;

	@Autowired
	private MemberRepository memberRepository;

	@Autowired
	private JdbcTemplate jdbcTemplate;

	@BeforeEach
	void setUp() {
		reportRepository.deleteAllInBatch();
		nightArchiveRepository.deleteAllInBatch();
		clock.setTo(Instant.parse("2026-11-09T09:00:00Z"));
	}

	@AfterEach
	void tearDown() {
		reportRepository.deleteAllInBatch();
		nightArchiveRepository.deleteAllInBatch();
	}

	@Test
	@DisplayName("열린 관측지마다 오늘 밤의 등급, 패턴, 추천 시간대, 예보 실행 시각을 한 줄씩 적는다")
	void recordsEveryOpenSite() {
		stubNight(0);

		int recorded = nightArchiveApplicationService.archiveTonight();

		int openSites = observationSpotDomainService.findRecommendable().size();
		List<NightArchive> rows = nightArchiveRepository.findAllByNightDate(NIGHT);
		assertThat(recorded).isEqualTo(openSites);
		assertThat(rows).hasSize(openSites);
		assertThat(rows).filteredOn(row -> row.getLevel() == RecommendationLevel.STRONG).isNotEmpty();
		assertThat(rows).allSatisfy(row -> {
			// 수도권 가까운 명소처럼 하늘이 밝은 곳은 맑아도 MAYBE에서 멈춘다(도시 불빛 상한)
			assertThat(row.getLevel()).isIn(RecommendationLevel.STRONG, RecommendationLevel.MAYBE);
			assertThat(row.getPattern()).isEqualTo(NightPattern.CLEAR_ALL_NIGHT);
			assertThat(row.getBestStart()).isNotNull();
			assertThat(row.getBestEnd()).isAfter(row.getBestStart());
			assertThat(row.getForecastIssuedAt()).isNotNull();
		});
	}

	@Test
	@DisplayName("같은 날 두 번 돌아도 명소마다 한 줄이고, 나중 평가로 덮어쓴다")
	void sameDayTwiceKeepsOneRow() {
		stubNight(0);
		nightArchiveApplicationService.archiveTonight();

		// 예보는 모델 실행 시각으로 캐시되므로, 다른 날씨를 주려면 캐시를 비운다
		flushRedis();
		externalApi.reset();
		stubNight(95);
		nightArchiveApplicationService.archiveTonight();

		int openSites = observationSpotDomainService.findRecommendable().size();
		List<NightArchive> rows = nightArchiveRepository.findAllByNightDate(NIGHT);
		assertThat(nightArchiveRepository.count()).isEqualTo(openSites);
		assertThat(rows).extracting(row -> row.getSpot().getId()).doesNotHaveDuplicates();
		assertThat(rows).allSatisfy(row -> {
			assertThat(row.getLevel()).isEqualTo(RecommendationLevel.NO);
			assertThat(row.getPattern()).isEqualTo(NightPattern.CLOUDY_ALL_NIGHT);
			assertThat(row.getBestStart()).isNull();
		});
	}

	@Test
	@DisplayName("예보를 받지 못하면 적지 않는다")
	void skipsWithoutForecast() {
		externalApi.openMeteoModelMetaFails();
		externalApi.openMeteoForecastFails();
		externalApi.metNorwayFails();

		assertThat(nightArchiveApplicationService.archiveTonight()).isZero();
		assertThat(nightArchiveRepository.count()).isZero();
	}

	@Test
	@DisplayName("문서의 쿼리로 후기와 그 밤의 평가를 나란히 뽑는다. 평가가 없는 밤의 후기와 좌표 후기는 빠진다")
	void reportsSideBySideWithArchive() {
		stubNight(0);
		nightArchiveApplicationService.archiveTonight();

		bookmarkRepository.deleteAllInBatch();
		memberRepository.deleteAllInBatch();
		Member member = memberRepository.save(Member.local("archive@example.com", "password", "기록자"));
		ObservationSpot anbandegi = observationRepository.findById(1L).orElseThrow();
		reportRepository.save(new ObservationReport(member, anbandegi, NIGHT, ReportOutcome.CLEAR,
			java.util.Set.of(ReportCondition.STREETLIGHTS), null, clock.instant()));
		reportRepository.save(new ObservationReport(member, anbandegi, NIGHT.minusDays(1), ReportOutcome.CLOUDED,
			java.util.Set.of(), null, clock.instant()));
		reportRepository.save(ObservationReport.at(member, anbandegi.getLatitude(), anbandegi.getLongitude(), true,
			null, NIGHT, ReportOutcome.CLOUDED, java.util.Set.of(), null, clock.instant()));

		List<Map<String, Object>> rows = jdbcTemplate.queryForList(REPORTS_WITH_ARCHIVE);

		assertThat(rows).hasSize(1);
		assertThat(rows.get(0))
			.containsEntry("outcome", "CLEAR")
			.containsEntry("conditions", "STREETLIGHTS")
			.containsEntry("level", "STRONG")
			.containsEntry("pattern", "CLEAR_ALL_NIGHT");
	}

	private void stubNight(int cloud) {
		externalApi.openMeteoModelMetaReturns("meta-ecmwf-ifs-20261123.json");
		externalApi.openMeteoForecastReturnsBodyForOthers(OpenMeteoNight.uniform(NIGHT, cloud));
	}

	private void flushRedis() {
		redis.execute((RedisCallback<Void>) connection -> {
			connection.serverCommands().flushDb();
			return null;
		});
	}
}
