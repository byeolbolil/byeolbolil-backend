package xyz.ncookie.stargazer.domain.recommend.application;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import lombok.extern.slf4j.Slf4j;
import xyz.ncookie.stargazer.domain.recommend.domain.NightArchiveDomainService;
import xyz.ncookie.stargazer.domain.recommend.domain.NightRecommendationDomainService;
import xyz.ncookie.stargazer.domain.recommend.model.ClosedPeriod;
import xyz.ncookie.stargazer.domain.recommend.model.LightCondition;
import xyz.ncookie.stargazer.domain.recommend.model.NightAssessment;
import xyz.ncookie.stargazer.domain.recommend.model.RecommendationPolicy;
import xyz.ncookie.stargazer.domain.skylight.domain.SkyLightDomainService;
import xyz.ncookie.stargazer.domain.spot.domain.ObservationSpotDomainService;
import xyz.ncookie.stargazer.domain.spot.entity.ObservationSpot;
import xyz.ncookie.stargazer.domain.weather.domain.WeatherDomainService;
import xyz.ncookie.stargazer.domain.weather.exception.WeatherException;
import xyz.ncookie.stargazer.domain.weather.model.WeatherForecast;
import xyz.ncookie.stargazer.global.time.NightDates;

/**
 * 열린 관측지마다 오늘 밤의 평가를 night_archive에 적는다. 관측 후기를 그 밤에 엔진이 한 말과 견주는 데 쓴다
 * (docs/decisions.md 2026-11-27 "관측 후기: 글 없이 고르는 것만 받는다").
 */
@Slf4j
@Service
public class NightArchiveApplicationService {

	private final ObservationSpotDomainService observationSpotDomainService;
	private final WeatherDomainService weatherDomainService;
	private final SkyLightDomainService skyLightDomainService;
	private final NightRecommendationDomainService nightRecommendationDomainService;
	private final NightArchiveDomainService nightArchiveDomainService;
	private final TransactionTemplate transactionTemplate;
	private final Clock clock;

	public NightArchiveApplicationService(
		ObservationSpotDomainService observationSpotDomainService,
		WeatherDomainService weatherDomainService,
		SkyLightDomainService skyLightDomainService,
		NightRecommendationDomainService nightRecommendationDomainService,
		NightArchiveDomainService nightArchiveDomainService,
		PlatformTransactionManager transactionManager,
		Clock clock
	) {
		this.observationSpotDomainService = observationSpotDomainService;
		this.weatherDomainService = weatherDomainService;
		this.skyLightDomainService = skyLightDomainService;
		this.nightRecommendationDomainService = nightRecommendationDomainService;
		this.nightArchiveDomainService = nightArchiveDomainService;
		this.transactionTemplate = new TransactionTemplate(transactionManager);
		this.clock = clock;
	}

	/**
	 * 오늘 밤을 적는다. 같은 날 두 번 돌면 나중 평가로 덮어써서 명소마다 한 줄이다.
	 * 예보를 받지 못한 곳은 건너뛰고, 예보는 외부 호출이라 트랜잭션 밖에서 받은 뒤 명소마다 따로 저장한다.
	 *
	 * @return 적은 명소의 수
	 */
	public int archiveTonight() {
		LocalDate tonight = NightDates.tonight(clock);
		List<ObservationSpot> spots = observationSpotDomainService.findRecommendable();

		int recorded = 0;
		for (ObservationSpot spot : spots) {
			Optional<Assessed> assessed = assess(spot, tonight);
			if (assessed.isEmpty()) {
				continue;
			}
			Assessed value = assessed.get();
			boolean closed = isClosedOn(spot, tonight);
			transactionTemplate.executeWithoutResult(status -> nightArchiveDomainService.record(
				spot, tonight, value.night(), value.forecast().source(), value.forecast().issuedAt(), closed));
			recorded++;
		}
		log.info("{} 밤의 평가를 {}곳 중 {}곳 적었다", tonight, spots.size(), recorded);
		return recorded;
	}

	private Optional<Assessed> assess(ObservationSpot spot, LocalDate tonight) {
		try {
			WeatherForecast forecast = weatherDomainService.getHourlyForecast(spot.getLatitude(), spot.getLongitude());
			List<NightAssessment> nights = nightRecommendationDomainService.assessNights(
				spot.getLatitude(), spot.getLongitude(), tonight, 1, NightDates.ZONE, lightOf(spot), forecast,
				RecommendationPolicy.DEFAULT);
			if (nights.isEmpty()) {
				log.warn("오늘 밤 예보가 없어 평가를 적지 않습니다. spot={}", spot.getTitle());
				return Optional.empty();
			}
			return Optional.of(new Assessed(nights.get(0), forecast));
		} catch (WeatherException e) {
			log.warn("예보를 받지 못해 평가를 적지 않습니다. spot={}", spot.getTitle());
			return Optional.empty();
		}
	}

	/** 밤 추천의 lightOf와 같은 조건이다. 같은 평가가 나와야 그 밤 화면에 보인 등급과 기록이 맞는다 */
	private LightCondition lightOf(ObservationSpot spot) {
		return skyLightDomainService.findSkyLight(spot.getLatitude(), spot.getLongitude())
			.map(sky -> new LightCondition(sky.skyBrightness(), sky.nearbyRadiance(), spot.getLightsInView(),
				skyLightDomainService.koreaRankOf(spot.getLatitude(), spot.getLongitude(), sky.skyBrightness())))
			.orElseGet(() -> new LightCondition(null, null, spot.getLightsInView()));
	}

	private static boolean isClosedOn(ObservationSpot spot, LocalDate date) {
		return spot.getClosedFrom() != null && spot.getClosedUntil() != null
			&& new ClosedPeriod(spot.getClosedFrom(), spot.getClosedUntil()).contains(date);
	}

	private record Assessed(NightAssessment night, WeatherForecast forecast) {
	}
}
