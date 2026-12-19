package xyz.ncookie.stargazer.domain.alert.application;

import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import lombok.extern.slf4j.Slf4j;
import xyz.ncookie.stargazer.domain.alert.domain.AlertDomainService;
import xyz.ncookie.stargazer.domain.alert.domain.NightAlertPlanner;
import xyz.ncookie.stargazer.domain.alert.entity.AlertSetting;
import xyz.ncookie.stargazer.domain.alert.model.AlertMessage;
import xyz.ncookie.stargazer.domain.alert.model.AlertPlace;
import xyz.ncookie.stargazer.domain.alert.model.AlertRun;
import xyz.ncookie.stargazer.domain.alert.model.PlaceNight;
import xyz.ncookie.stargazer.domain.alert.model.SentAlert;
import xyz.ncookie.stargazer.domain.bookmark.domain.BookmarkDomainService;
import xyz.ncookie.stargazer.domain.bookmark.entity.Bookmark;
import xyz.ncookie.stargazer.domain.member.domain.MemberDomainService;
import xyz.ncookie.stargazer.domain.plan.domain.PlanDomainService;
import xyz.ncookie.stargazer.domain.plan.model.PlannedPlace;
import xyz.ncookie.stargazer.domain.recommend.domain.NightRecommendationDomainService;
import xyz.ncookie.stargazer.domain.recommend.model.ClosedPeriod;
import xyz.ncookie.stargazer.domain.recommend.model.LightCondition;
import xyz.ncookie.stargazer.domain.recommend.model.NightAssessment;
import xyz.ncookie.stargazer.domain.recommend.model.RecommendationLevel;
import xyz.ncookie.stargazer.domain.recommend.model.RecommendationPolicy;
import xyz.ncookie.stargazer.domain.skylight.domain.SkyLightDomainService;
import xyz.ncookie.stargazer.domain.spot.entity.ObservationSpot;
import xyz.ncookie.stargazer.domain.weather.domain.WeatherDomainService;
import xyz.ncookie.stargazer.domain.weather.exception.WeatherException;
import xyz.ncookie.stargazer.domain.weather.model.ForecastCell;
import xyz.ncookie.stargazer.domain.weather.model.WeatherForecast;
import xyz.ncookie.stargazer.global.time.NightDates;

/**
 * 하루 두 번, 알림을 켠 사람마다 저장한 장소를 평가해 알림을 한 건까지 보낸다
 * (docs/decisions.md 2026-11-27 "좋은 밤 알림").
 *
 * 무엇을 보낼지는 NightAlertPlanner가 정하고, 여기서는 평가할 장소와 예보를 모으고 보낸 뒤 기록한다.
 * 한 사람의 실패(예보, 푸시 서비스, 예외)는 그 사람에서 끝나고 다음 사람으로 넘어간다.
 * 예보는 한 번의 실행 안에서 0.05° 칸마다 한 번만 받는다. 칸 너머의 중복은 ForecastCache가 막는다.
 */
@Slf4j
@Service
public class NightAlertApplicationService {

	private final AlertDomainService alertDomainService;
	private final NightAlertPlanner nightAlertPlanner;
	private final AlertDelivery alertDelivery;
	private final MemberDomainService memberDomainService;
	private final BookmarkDomainService bookmarkDomainService;
	private final WeatherDomainService weatherDomainService;
	private final SkyLightDomainService skyLightDomainService;
	private final NightRecommendationDomainService nightRecommendationDomainService;
	private final PlanDomainService planDomainService;
	private final TransactionTemplate transactionTemplate;
	private final Clock clock;

	public NightAlertApplicationService(
		AlertDomainService alertDomainService,
		NightAlertPlanner nightAlertPlanner,
		AlertDelivery alertDelivery,
		MemberDomainService memberDomainService,
		BookmarkDomainService bookmarkDomainService,
		WeatherDomainService weatherDomainService,
		SkyLightDomainService skyLightDomainService,
		NightRecommendationDomainService nightRecommendationDomainService,
		PlanDomainService planDomainService,
		PlatformTransactionManager transactionManager,
		Clock clock
	) {
		this.alertDomainService = alertDomainService;
		this.nightAlertPlanner = nightAlertPlanner;
		this.alertDelivery = alertDelivery;
		this.memberDomainService = memberDomainService;
		this.bookmarkDomainService = bookmarkDomainService;
		this.weatherDomainService = weatherDomainService;
		this.skyLightDomainService = skyLightDomainService;
		this.nightRecommendationDomainService = nightRecommendationDomainService;
		this.planDomainService = planDomainService;
		this.transactionTemplate = new TransactionTemplate(transactionManager);
		this.clock = clock;
	}

	/**
	 * @return 알림을 받은 사람의 수
	 */
	public int run(AlertRun run) {
		if (!alertDelivery.isEnabled()) {
			log.info("VAPID 키가 없어 {} 알림을 건너뛴다", run);
			return 0;
		}
		LocalDate tonight = NightDates.tonight(clock);
		List<Recipient> recipients = transactionTemplate.execute(status -> recipients(tonight));
		Map<ForecastCell, Optional<WeatherForecast>> forecasts = new HashMap<>();

		int notified = 0;
		for (Recipient recipient : recipients) {
			try {
				if (notify(run, tonight, recipient, forecasts)) {
					notified++;
				}
			} catch (RuntimeException e) {
				log.error("회원 {}의 {} 알림이 실패했다. 다음 사람으로 넘어간다", recipient.memberId(), run, e);
			}
		}
		log.info("{} {} 알림: 대상 {}명, 보낸 사람 {}명", tonight, run, recipients.size(), notified);
		return notified;
	}

	private boolean notify(AlertRun run, LocalDate tonight, Recipient recipient,
		Map<ForecastCell, Optional<WeatherForecast>> forecasts) {
		if (recipient.targets().isEmpty() || recipient.places().isEmpty()) {
			return false;
		}
		LocalDate first = run.firstNight(tonight);
		List<PlaceNight> nights = new ArrayList<>();
		for (Placed placed : recipient.places()) {
			Optional<WeatherForecast> forecast = forecasts.computeIfAbsent(
				ForecastCell.of(placed.place().latitude(), placed.place().longitude()),
				cell -> forecastAt(placed.place()));
			forecast.ifPresent(value -> nightRecommendationDomainService.assessNights(
					placed.place().latitude(), placed.place().longitude(), first, run.nights(), NightDates.ZONE,
					lightOf(placed), value, recipient.policy()).stream()
				.filter(night -> !isPlanned(recipient.planned(), placed.place(), night))
				.map(night -> placeNight(placed.place(), night))
				.forEach(nights::add));
		}

		Optional<AlertMessage> message = nightAlertPlanner.plan(
			run, tonight, recipient.threshold(), nights, recipient.sent());
		if (message.isEmpty()) {
			return false;
		}
		int accepted = alertDelivery.send(recipient.targets(), message.get());
		if (accepted == 0) {
			log.warn("회원 {}의 {} 알림을 받은 기기가 없다", recipient.memberId(), message.get().kind());
			return false;
		}
		transactionTemplate.executeWithoutResult(status -> alertDomainService.recordSent(
			memberDomainService.findById(recipient.memberId()), message.get(), clock.instant()));
		return true;
	}

	/** 알림을 켠 사람마다 기기, 저장한 장소, 이미 보낸 알림을 트랜잭션 안에서 값으로 옮긴다 */
	private List<Recipient> recipients(LocalDate tonight) {
		List<Recipient> recipients = new ArrayList<>();
		for (AlertSetting setting : alertDomainService.findEnabledSettings()) {
			Long memberId = setting.getMember().getId();
			List<AlertDelivery.Target> targets = alertDomainService.findSubscriptions(memberId).stream()
				.map(AlertDelivery.Target::of)
				.toList();
			List<Placed> places = bookmarkDomainService.findAlertTargets(memberId).stream()
				.filter(bookmark -> bookmark.getLatitude() != null && bookmark.getLongitude() != null)
				.map(NightAlertApplicationService::placedOf)
				.toList();
			List<SentAlert> sent = alertDomainService.findSent(memberId, tonight, tonight.plusDays(2));
			List<PlannedPlace> planned = planDomainService.findPlannedPlaces(memberId, tonight, tonight.plusDays(2));
			recipients.add(new Recipient(memberId, setting.getMinLevel(), setting.policy(), targets, places, sent,
				planned));
		}
		return recipients;
	}

	private Optional<WeatherForecast> forecastAt(AlertPlace place) {
		try {
			return Optional.of(weatherDomainService.getHourlyForecast(place.latitude(), place.longitude()));
		} catch (WeatherException e) {
			log.warn("예보를 받지 못해 알림 평가에서 뺀다. place={}", place.name());
			return Optional.empty();
		}
	}

	/** 밤 추천의 lightOf와 같은 조건이다. 같은 평가가 나와야 알림과 화면이 같은 등급을 말한다 */
	private LightCondition lightOf(Placed placed) {
		AlertPlace place = placed.place();
		return skyLightDomainService.findSkyLight(place.latitude(), place.longitude())
			.map(sky -> new LightCondition(sky.skyBrightness(), sky.nearbyRadiance(), placed.lightsInView(),
				skyLightDomainService.koreaRankOf(place.latitude(), place.longitude(), sky.skyBrightness())))
			.orElseGet(() -> new LightCondition(null, null, placed.lightsInView()));
	}

	private static Placed placedOf(Bookmark bookmark) {
		ObservationSpot spot = bookmark.getSpot();
		ClosedPeriod closed = (spot != null && spot.getClosedFrom() != null && spot.getClosedUntil() != null)
			? new ClosedPeriod(spot.getClosedFrom(), spot.getClosedUntil()) : null;
		String name = bookmark.getName() != null && !bookmark.getName().isBlank() ? bookmark.getName() : "북마크한 곳";
		AlertPlace place = new AlertPlace(name, spot != null ? spot.getId() : null,
			bookmark.getLatitude(), bookmark.getLongitude(), closed);
		return new Placed(place, spot != null ? spot.getLightsInView() : null);
	}

	/**
	 * 그 밤에 그곳을 계획해 두었으면 계획 알림(PlanWatchApplicationService)이 따로 알리므로 여기서는 뺀다.
	 * 같은 사람이 같은 곳 같은 밤의 알림을 두 번 받지 않게 하려는 것이다(docs/decisions.md 2026-12-20).
	 */
	private static boolean isPlanned(List<PlannedPlace> planned, AlertPlace place, NightAssessment night) {
		return planned.stream().anyMatch(plan -> plan.matches(
			night.date(), place.spotId(), place.latitude(), place.longitude()));
	}

	private static PlaceNight placeNight(AlertPlace place, NightAssessment night) {
		return new PlaceNight(place, night.date(), night.level(), night.quality(),
			night.bestWindow() != null ? night.bestWindow().start() : null);
	}

	private record Placed(AlertPlace place, Double lightsInView) {
	}

	private record Recipient(
		Long memberId,
		RecommendationLevel threshold,
		RecommendationPolicy policy,
		List<AlertDelivery.Target> targets,
		List<Placed> places,
		List<SentAlert> sent,
		List<PlannedPlace> planned
	) {
	}
}
