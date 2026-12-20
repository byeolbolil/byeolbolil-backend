package xyz.ncookie.stargazer.domain.recommend.application;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.extern.slf4j.Slf4j;
import xyz.ncookie.stargazer.domain.bookmark.domain.BookmarkDomainService;
import xyz.ncookie.stargazer.domain.bookmark.entity.Bookmark;
import xyz.ncookie.stargazer.domain.recommend.application.dto.GetDarkerPlacesCommand;
import xyz.ncookie.stargazer.domain.recommend.application.dto.GetMoonCalendarCommand;
import xyz.ncookie.stargazer.domain.recommend.application.dto.GetNightRecommendationCommand;
import xyz.ncookie.stargazer.domain.recommend.application.dto.GetSkyCommand;
import xyz.ncookie.stargazer.domain.recommend.application.dto.GetSkyEventsCommand;
import xyz.ncookie.stargazer.domain.recommend.application.dto.GetWeekOutlookCommand;
import xyz.ncookie.stargazer.domain.recommend.domain.NightRecommendationDomainService;
import xyz.ncookie.stargazer.domain.recommend.domain.NightSkyDomainService;
import xyz.ncookie.stargazer.domain.recommend.dto.response.BestNightsResponse;
import xyz.ncookie.stargazer.domain.recommend.dto.response.DarkerPlacesResponse;
import xyz.ncookie.stargazer.domain.recommend.dto.response.MoonCalendarResponse;
import xyz.ncookie.stargazer.domain.recommend.dto.response.NightRecommendationResponse;
import xyz.ncookie.stargazer.domain.recommend.dto.response.NightSummaryResponse;
import xyz.ncookie.stargazer.domain.recommend.dto.response.PlaceSky;
import xyz.ncookie.stargazer.domain.recommend.dto.response.SkyEventsResponse;
import xyz.ncookie.stargazer.domain.recommend.dto.response.SkyResponse;
import xyz.ncookie.stargazer.domain.recommend.dto.response.WeekOutlookResponse;
import xyz.ncookie.stargazer.domain.recommend.engine.NightAssessmentEngine;
import xyz.ncookie.stargazer.domain.recommend.engine.TravelEstimator;
import xyz.ncookie.stargazer.domain.recommend.exception.RecommendErrorCode;
import xyz.ncookie.stargazer.domain.recommend.exception.RecommendException;
import xyz.ncookie.stargazer.domain.recommend.model.CandidatePlace;
import xyz.ncookie.stargazer.domain.recommend.model.ClosedPeriod;
import xyz.ncookie.stargazer.domain.recommend.model.LightCondition;
import xyz.ncookie.stargazer.domain.recommend.model.LightsView;
import xyz.ncookie.stargazer.domain.recommend.model.MoonNight;
import xyz.ncookie.stargazer.domain.recommend.model.NightAssessment;
import xyz.ncookie.stargazer.domain.recommend.model.NightSky;
import xyz.ncookie.stargazer.domain.recommend.model.PlaceAmenities;
import xyz.ncookie.stargazer.domain.recommend.model.PlaceGuide;
import xyz.ncookie.stargazer.domain.recommend.model.PlaceLink;
import xyz.ncookie.stargazer.domain.recommend.model.PlacePoint;
import xyz.ncookie.stargazer.domain.recommend.model.PlaceVideo;
import xyz.ncookie.stargazer.domain.recommend.model.PlaceRecommendation;
import xyz.ncookie.stargazer.domain.recommend.model.PlaceType;
import xyz.ncookie.stargazer.domain.recommend.model.RecommendationLevel;
import xyz.ncookie.stargazer.domain.recommend.model.RecommendationPolicy;
import xyz.ncookie.stargazer.domain.recommend.model.TravelEstimate;
import xyz.ncookie.stargazer.domain.recommend.model.WeekOutlook;
import xyz.ncookie.stargazer.domain.skyevent.domain.SkyEventDomainService;
import xyz.ncookie.stargazer.domain.skyevent.model.SkyEvent;
import xyz.ncookie.stargazer.domain.spot.domain.ObservationSpotDomainService;
import xyz.ncookie.stargazer.domain.spot.entity.ObservationSpot;
import xyz.ncookie.stargazer.domain.spot.entity.OvernightPolicy;
import xyz.ncookie.stargazer.domain.spot.entity.RestroomStatus;
import xyz.ncookie.stargazer.domain.skylight.domain.SkyLightDomainService;
import xyz.ncookie.stargazer.domain.skylight.exception.SkyLightErrorCode;
import xyz.ncookie.stargazer.domain.skylight.exception.SkyLightException;
import xyz.ncookie.stargazer.domain.skylight.model.CountryRank;
import xyz.ncookie.stargazer.domain.skylight.model.LightsInView;
import xyz.ncookie.stargazer.domain.skylight.model.ReachableCell;
import xyz.ncookie.stargazer.domain.skylight.model.SkyLight;
import xyz.ncookie.stargazer.domain.weather.domain.WeatherDomainService;
import xyz.ncookie.stargazer.domain.weather.exception.WeatherException;
import xyz.ncookie.stargazer.domain.weather.model.WeatherForecast;
import xyz.ncookie.stargazer.global.time.NightDates;

/**
 * 하룻밤의 장소별 추천을 만든다. 후보는 기본 추천 명소와, 로그인했다면 내 장소다.
 */
@Slf4j
@Service
public class NightRecommendationApplicationService {

	// 지금은 국내 장소만 다루므로 날짜와 시각을 모두 한국 시간으로 읽는다. 새벽 4시 경계는 NightDates에 있다
	private static final ZoneId ZONE = NightDates.ZONE;

	// 오늘 밤을 포함해 7일. 예보를 168시간 받으므로 그 안에서만 날짜를 고를 수 있다.
	private static final int SELECTABLE_DAYS = 7;

	// 정책: 달력은 오늘 밤부터 6주. 삭망월(약 29.5일)보다 길어서 어느 날 열어도 다음 그믐과 그 앞뒤 밤이 들어간다.
	private static final int MOON_CALENDAR_DAYS = 42;

	private final NightRecommendationDomainService nightRecommendationDomainService;
	private final NightSkyDomainService nightSkyDomainService;
	private final SkyEventDomainService skyEventDomainService;
	private final WeatherDomainService weatherDomainService;
	private final SkyLightDomainService skyLightDomainService;
	private final BookmarkDomainService bookmarkDomainService;
	private final ObservationSpotDomainService observationSpotDomainService;
	private final Executor recommendTaskExecutor;
	private final Clock clock;

	public NightRecommendationApplicationService(
		NightRecommendationDomainService nightRecommendationDomainService,
		NightSkyDomainService nightSkyDomainService,
		SkyEventDomainService skyEventDomainService,
		WeatherDomainService weatherDomainService,
		SkyLightDomainService skyLightDomainService,
		BookmarkDomainService bookmarkDomainService,
		ObservationSpotDomainService observationSpotDomainService,
		@Qualifier("recommendTaskExecutor") Executor recommendTaskExecutor,
		Clock clock
	) {
		this.nightRecommendationDomainService = nightRecommendationDomainService;
		this.nightSkyDomainService = nightSkyDomainService;
		this.skyEventDomainService = skyEventDomainService;
		this.weatherDomainService = weatherDomainService;
		this.skyLightDomainService = skyLightDomainService;
		this.bookmarkDomainService = bookmarkDomainService;
		this.observationSpotDomainService = observationSpotDomainService;
		this.recommendTaskExecutor = recommendTaskExecutor;
		this.clock = clock;
	}

	@Transactional(readOnly = true)
	public NightRecommendationResponse recommend(GetNightRecommendationCommand requested) {
		GetNightRecommendationCommand command = withSupportedOrigin(requested);
		LocalDate tonight = tonight();
		LocalDate date = (command.date() != null) ? command.date() : tonight;
		if (date.isBefore(tonight) || !date.isBefore(tonight.plusDays(SELECTABLE_DAYS))) {
			throw new RecommendException(RecommendErrorCode.DATE_OUT_OF_RANGE);
		}

		// 그 밤에 길이 막혀 있는 명소는 후보에서 빼고, 지도에 따로 보이도록 closedPlaces로 돌려준다
		List<CandidatePlace> all = candidates(command.memberId());
		List<CandidatePlace> candidates = all.stream()
			.filter(place -> !place.isClosedOn(date))
			.toList();
		List<NightRecommendationResponse.ClosedPlace> closedPlaces = closedPlaces(all, List.of(date), command);

		// 외부 호출인 예보를 병렬로 받는다.
		List<CompletableFuture<Optional<PlaceRecommendation>>> futures = new ArrayList<>();
		for (CandidatePlace place : candidates) {
			LightCondition light = lightOf(place);
			futures.add(CompletableFuture.supplyAsync(
				() -> evaluate(place, date, light, command), recommendTaskExecutor));
		}

		List<PlaceRecommendation> evaluated = futures.stream()
			.map(CompletableFuture::join)
			.flatMap(Optional::stream)
			.toList();

		List<PlaceRecommendation> withinReach = evaluated.stream()
			.filter(recommendation -> nightRecommendationDomainService.isWithinReach(
				recommendation.travel(), command.maxTravelMinutes()))
			.toList();

		List<SkyEvent> events = eventsOn(date);
		List<NightRecommendationResponse.Place> places = nightRecommendationDomainService.rank(withinReach).stream()
			.map(recommendation -> NightRecommendationResponse.Place.of(
				recommendation,
				nightSkyDomainService.nightSky(
					recommendation.place().latitude(), recommendation.place().longitude(), date, ZONE, events),
				ZONE,
				command.detail()))
			.toList();

		return new NightRecommendationResponse(
			date.toString(),
			NightRecommendationResponse.Criteria.of(command.policy(), command.maxTravelMinutes()),
			candidates.size(),
			evaluated.size(),
			evaluated.size() - withinReach.size(),
			places,
			closedPlaces
		);
	}

	/**
	 * 첫 밤부터 마지막 밤까지 가운데 장소마다 가장 좋은 밤을 골라, 그 밤끼리 견주어 장소를 늘어놓는다.
	 * "이번 주에 갈 만한 곳"처럼 밤을 정하지 않고 장소를 묻는 말에 답한다. 후보는 밤 추천과 같은 규칙이다.
	 * 나갈 만한 밤이 하나도 없으면 까닭과 다음 기회를 함께 준다.
	 *
	 * @param requested date가 첫 밤이고, null이면 오늘 밤이다
	 * @param lastNight 마지막 밤. 예보가 닿지 않는 밤이면 닿는 마지막 밤까지만 본다
	 */
	@Transactional(readOnly = true)
	public BestNightsResponse recommendBestNights(GetNightRecommendationCommand requested, LocalDate lastNight) {
		GetNightRecommendationCommand command = withSupportedOrigin(requested);
		LocalDate tonight = tonight();
		LocalDate start = (command.date() != null) ? command.date() : tonight;
		LocalDate lastSelectable = tonight.plusDays(SELECTABLE_DAYS - 1);
		if (start.isBefore(tonight) || start.isAfter(lastSelectable)) {
			throw new RecommendException(RecommendErrorCode.DATE_OUT_OF_RANGE);
		}
		if (lastNight.isBefore(start)) {
			throw new RecommendException(RecommendErrorCode.END_BEFORE_START);
		}
		LocalDate end = lastNight.isAfter(lastSelectable) ? lastSelectable : lastNight;
		List<LocalDate> dates = start.datesUntil(end.plusDays(1)).toList();

		// 하룻밤이라도 길이 열리면 후보로 두고, 막힌 밤만 평가에서 뺀다
		List<CandidatePlace> all = candidates(command.memberId());
		List<CandidatePlace> candidates = all.stream()
			.filter(place -> !dates.stream().allMatch(place::isClosedOn))
			.toList();

		// 다음 기회를 찾을 수 있게 마지막 밤 뒤로 예보가 닿는 밤까지 함께 평가한다. 예보는 장소마다 한 번만 받는다
		List<LocalDate> forecastDates = start.datesUntil(lastSelectable.plusDays(1)).toList();
		List<CompletableFuture<List<PlaceRecommendation>>> futures = new ArrayList<>();
		for (CandidatePlace place : candidates) {
			LightCondition light = lightOf(place);
			futures.add(CompletableFuture.supplyAsync(
				() -> evaluateNights(place, forecastDates, light, command), recommendTaskExecutor));
		}
		List<List<PlaceRecommendation>> nightsByPlace = futures.stream().map(CompletableFuture::join).toList();
		List<PlaceRecommendation> evaluated = nightsByPlace.stream()
			.map(nights -> nightRecommendationDomainService.bestNight(
				nights.stream().filter(night -> !night.night().date().isAfter(end)).toList()))
			.flatMap(Optional::stream)
			.toList();
		List<PlaceRecommendation> withinReach = evaluated.stream()
			.filter(recommendation -> nightRecommendationDomainService.isWithinReach(
				recommendation.travel(), command.maxTravelMinutes()))
			.toList();

		Map<LocalDate, List<SkyEvent>> events = skyEventDomainService.findBetween(start, end.plusDays(1)).stream()
			.collect(Collectors.groupingBy(SkyEvent::night));
		List<BestNightsResponse.Pick> picks = nightRecommendationDomainService.rankAcrossNights(withinReach).stream()
			.map(recommendation -> {
				LocalDate date = recommendation.night().date();
				return new BestNightsResponse.Pick(date.toString(), NightRecommendationResponse.Place.of(
					recommendation,
					nightSkyDomainService.nightSky(
						recommendation.place().latitude(), recommendation.place().longitude(), date, ZONE,
						events.getOrDefault(date, List.of())),
					ZONE,
					command.detail()));
			})
			.toList();

		return new BestNightsResponse(start.toString(), end.toString(), candidates.size(), evaluated.size(),
			evaluated.size() - withinReach.size(), picks, closedPlaces(all, dates, command),
			skipOf(withinReach, nightsByPlace, end, lastSelectable, command));
	}

	/**
	 * 고른 밤이 모두 나갈 만하지 않을 때의 까닭과 다음 기회. 예보가 닿는 밤에서 먼저 찾고, 없으면 그 뒤로 달이 방해하지 않는
	 * 기간을 달의 위치만으로 찾는다.
	 *
	 * @return 나갈 만한 밤이 있거나 한도 안에 장소가 없으면 null
	 */
	private BestNightsResponse.Skip skipOf(
		List<PlaceRecommendation> picks, List<List<PlaceRecommendation>> nightsByPlace, LocalDate end,
		LocalDate lastSelectable, GetNightRecommendationCommand command
	) {
		if (picks.isEmpty()
			|| picks.stream().anyMatch(pick -> nightRecommendationDomainService.isWorthGoing(pick.night()))) {
			return null;
		}
		boolean brightMoon = picks.stream().anyMatch(pick -> pick.night().level().isAbove(RecommendationLevel.MAYBE));

		Optional<LocalDate> nextGoodNight = nightsByPlace.stream()
			.flatMap(List::stream)
			.filter(night -> night.night().date().isAfter(end))
			.filter(night -> nightRecommendationDomainService.isWithinReach(night.travel(), command.maxTravelMinutes()))
			.filter(night -> nightRecommendationDomainService.isWorthGoing(night.night()))
			.map(night -> night.night().date())
			.min(Comparator.naturalOrder());
		if (nextGoodNight.isPresent()) {
			return new BestNightsResponse.Skip(brightMoon, nextGoodNight.get(), null, null);
		}

		// 달이 뜨고 지는 시각은 국내에서 수십 분 안에서만 달라서, 출발지를 모르면 아무 후보의 자리로 계산해도 된다
		CandidatePlace place = picks.get(0).place();
		double latitude = command.hasOrigin() ? command.originLatitude() : place.latitude();
		double longitude = command.hasOrigin() ? command.originLongitude() : place.longitude();
		return nightRecommendationDomainService.firstDarkPeriod(
				nightRecommendationDomainService.moonNights(
					latitude, longitude, lastSelectable.plusDays(1), MOON_CALENDAR_DAYS, ZONE),
				command.policy().preferBefore(), ZONE)
			.map(period -> new BestNightsResponse.Skip(
				brightMoon, null, period, period.from().minusDays(SELECTABLE_DAYS - 1)))
			.orElseGet(() -> new BestNightsResponse.Skip(brightMoon, null, null, null));
	}

	/**
	 * 오늘 밤부터 7일의 밤마다 후보 가운데 가장 좋은 등급. 밤을 고르기 전에 어느 밤이 좋은지 보여 주는 데 쓴다.
	 * 후보와 이동 시간 한도를 밤 추천과 같게 적용하므로, 밤마다의 등급은 그 밤 추천의 첫 장소 등급과 같다.
	 * 예보를 받지 못한 장소는 빼고, 평가한 장소가 하나도 없는 밤은 등급 없이 돌려준다.
	 */
	@Transactional(readOnly = true)
	public NightSummaryResponse summarize(GetNightRecommendationCommand requested) {
		GetNightRecommendationCommand command = withSupportedOrigin(requested);
		LocalDate tonight = tonight();

		// 이동 시간은 날짜와 상관없으므로, 한도를 넘는 곳은 예보를 받기 전에 뺀다.
		List<CandidatePlace> withinReach = candidates(command.memberId()).stream()
			.filter(place -> nightRecommendationDomainService.isWithinReach(
				nightRecommendationDomainService.travelTo(place, command.originLatitude(), command.originLongitude()),
				command.maxTravelMinutes()))
			.toList();

		List<CompletableFuture<List<NightAssessment>>> futures = new ArrayList<>();
		for (CandidatePlace place : withinReach) {
			LightCondition light = lightOf(place);
			// 길이 막혀 있는 밤은 그 장소의 평가에서 뺀다. 밤 추천에서 그 장소가 빠지는 것과 맞춘다
			futures.add(CompletableFuture.supplyAsync(
				() -> outlookOrEmpty(place, light, tonight, command.policy()).nights().stream()
					.filter(night -> !place.isClosedOn(night.date()))
					.toList(),
				recommendTaskExecutor));
		}
		List<List<NightAssessment>> nightsByPlace = futures.stream().map(CompletableFuture::join).toList();

		return NightSummaryResponse.of(
			tonight,
			SELECTABLE_DAYS,
			command.policy(),
			command.maxTravelMinutes(),
			nightRecommendationDomainService.bestLevelByNight(nightsByPlace),
			nightRecommendationDomainService.goodCountByNight(nightsByPlace),
			skyEventDomainService.findBetween(tonight, tonight.plusDays(SELECTABLE_DAYS)).stream()
				.collect(Collectors.groupingBy(SkyEvent::night)),
			ZONE
		);
	}

	/**
	 * 명소 번호나 좌표로 고른 한 장소의 이번 주 밤. 예보를 받지 못하면 예외로 알린다.
	 * 명소 번호로 물으면 밤 추천의 후보와 같게 직접 보이는 불빛을 넣고, 길이 막혀 있는 밤은 뺀다.
	 */
	public WeekOutlookResponse weekAt(GetWeekOutlookCommand command) {
		CandidatePlace place;
		if (command.spotId() != null) {
			place = spotPlace(command.spotId());
		} else if (command.latitude() != null && command.longitude() != null) {
			place = new CandidatePlace(null, null, null, null, null, command.latitude(), command.longitude());
		} else {
			throw new RecommendException(RecommendErrorCode.LOCATION_REQUIRED);
		}
		skyLightDomainService.requireSupported(place.latitude(), place.longitude());
		LocalDate tonight = tonight();
		WeatherForecast forecast = weatherDomainService.getHourlyForecast(place.latitude(), place.longitude());

		WeekOutlook outlook = outlookOf(place, lightOf(place), forecast, tonight, command.policy());
		return WeekOutlookResponse.of(tonight, SELECTABLE_DAYS, command.policy(), List.of(outlook), ZONE);
	}

	/**
	 * 명소 번호나 좌표로 고른 한 장소의 하늘 값. weekAt과 같은 장소와 불빛 조건(명소면 직접 보이는 불빛까지)으로 구하므로
	 * /week의 places[] 값과 같다. 예보를 받지 않아서 지난 밤의 계획이나 예보를 받지 못한 때에도 쓴다(plan 도메인).
	 */
	public PlaceSky placeSkyAt(Long spotId, double latitude, double longitude) {
		CandidatePlace place = (spotId != null) ? spotPlace(spotId)
			: new CandidatePlace(null, null, null, null, null, latitude, longitude);
		return PlaceSky.of(lightOf(place));
	}

	/**
	 * 한 좌표의 하늘 밝기. 지도에서 고른 자리가 얼마나 어두운지 보여 줄 때 쓴다. 예보를 받지 않으므로 가볍다.
	 * 지원 범위 밖이어도 세계 자료로 답한다. 그곳의 밤 평가는 하지 않으므로 응답에 지원 범위인지를 싣는다.
	 */
	public SkyResponse skyAt(GetSkyCommand command) {
		double latitude = command.latitude();
		double longitude = command.longitude();
		SkyLight sky = skyLightDomainService.findSkyLightWorldwide(latitude, longitude)
			.orElseThrow(() -> new SkyLightException(SkyLightErrorCode.NO_SKY_DATA));
		Integer koreaRank = skyLightDomainService.koreaRankOf(latitude, longitude, sky.skyBrightness());
		LightCondition light = new LightCondition(sky.skyBrightness(), sky.nearbyRadiance(), null, koreaRank);
		// 나라별 순위는 남한 밖에서만, 이 응답에만 싣는다. 밤 평가와 하늘 등급은 국내 순위만 본다
		CountryRank countryRank = (koreaRank == null)
			? skyLightDomainService.countryRankOf(latitude, longitude, sky.skyBrightness()).orElse(null)
			: null;
		// 직접 보이는 불빛은 이 응답에만 싣는다. 밤 평가는 명소의 정밀한 값만 본다
		LightsInView lightsInView = skyLightDomainService.findLightsInView(latitude, longitude).orElse(null);
		return SkyResponse.of(latitude, longitude, light, countryRank, lightsInView,
			skyLightDomainService.isSupported(latitude, longitude));
	}

	/**
	 * 한 좌표보다 어두우면서 차로 닿을 수 있는 가까운 곳. 지도에서 고른 자리의 둘레에서 자기만의 자리를 찾을 때 쓴다.
	 * 예보를 받지 않는다. 찾은 곳의 밤은 화면이 그 좌표로 이번 주 평가를 따로 묻는다.
	 */
	public DarkerPlacesResponse darkerPlacesAt(GetDarkerPlacesCommand command) {
		double latitude = command.latitude();
		double longitude = command.longitude();
		skyLightDomainService.requireSupported(latitude, longitude);

		// 둘레가 밝은 칸은 밤 평가가 "별 보기 아쉬워요"까지만 주는 곳이라 권하지 않는다
		List<DarkerPlacesResponse.Place> places = skyLightDomainService
			.findDarkerPlaces(latitude, longitude, command.radiusKm(), sky -> NightAssessmentEngine.hasLitSurroundings(
				new LightCondition(sky.skyBrightness(), sky.nearbyRadiance(), null)),
				lights -> LightsView.of(lights.median(), lights.max()) == LightsView.DIRECT)
			.stream()
			.map(place -> {
				ReachableCell cell = place.cell();
				LightCondition light = new LightCondition(place.sky().skyBrightness(), place.sky().nearbyRadiance(),
					null, skyLightDomainService.koreaRankOf(cell.latitude(), cell.longitude(),
					place.sky().skyBrightness()));
				TravelEstimate travel = TravelEstimator.estimate(latitude, longitude, cell.latitude(), cell.longitude());
				return DarkerPlacesResponse.Place.of(cell.latitude(), cell.longitude(), travel, place.withinKm(),
					light, cell.parking(), cell.viewpoint(), cell.smallRoad());
			})
			.toList();
		CandidatePlace origin = new CandidatePlace(null, null, null, null, null, latitude, longitude);
		return DarkerPlacesResponse.of(latitude, longitude, command.radiusKm(), lightOf(origin), places);
	}

	/**
	 * 한 좌표에서 본 앞으로 6주의 달. 예보를 보지 않으므로 날씨가 닿지 않는 날까지 계획할 수 있다.
	 */
	public MoonCalendarResponse moonCalendarAt(GetMoonCalendarCommand command) {
		skyLightDomainService.requireSupported(command.latitude(), command.longitude());
		LocalDate tonight = tonight();
		List<MoonNight> nights = nightRecommendationDomainService.moonNights(
			command.latitude(), command.longitude(), tonight, MOON_CALENDAR_DAYS, ZONE);
		List<NightSky> skies = skiesOf(command.latitude(), command.longitude(), tonight, MOON_CALENDAR_DAYS);
		LocalDate milkyWayNext = nightSkyDomainService
			.nextMilkyWayNight(command.latitude(), command.longitude(), tonight, ZONE)
			.orElse(null);
		return MoonCalendarResponse.of(command.latitude(), command.longitude(), nights, skies, milkyWayNext, ZONE);
	}

	/**
	 * 오늘 밤부터 다가오는 천문 현상. 위치를 보내면 그 자리에서 복사점이나 월식이 보이는 구간과 그 밤의 달을 함께 준다.
	 * 예보를 보지 않으므로 날씨가 닿지 않는 날의 현상도 미리 볼 수 있다.
	 */
	public SkyEventsResponse eventsAt(GetSkyEventsCommand requested) {
		// 지원 범위 밖의 위치는 보내지 않은 것으로 본다. 해외 GPS가 와도 현상 목록은 그대로 줄 수 있다
		GetSkyEventsCommand command = (requested.hasLocation()
			&& !skyLightDomainService.isSupported(requested.latitude(), requested.longitude()))
			? new GetSkyEventsCommand(null, null) : requested;
		LocalDate tonight = tonight();
		LocalDate forecastEnd = tonight.plusDays(SELECTABLE_DAYS);
		List<SkyEventsResponse.Item> items = skyEventDomainService.findFrom(tonight).stream()
			.map(event -> {
				boolean withinForecast = event.night().isBefore(forecastEnd);
				if (!command.hasLocation()) {
					return SkyEventsResponse.Item.of(event, withinForecast, ZONE);
				}
				return SkyEventsResponse.Item.located(
					nightSkyDomainService.nightEvent(event, command.latitude(), command.longitude(), ZONE),
					nightSkyDomainService.nightMoon(command.latitude(), command.longitude(), event.night(), ZONE),
					withinForecast,
					ZONE);
			})
			.toList();
		return SkyEventsResponse.of(tonight, command.latitude(), command.longitude(), items);
	}

	/**
	 * 저장한 장소들의 이번 주 밤. 로그인하지 않았으면 장소가 없다.
	 * 예보를 받지 못한 장소는 빼지 않고 밤이 없는 채로 돌려준다. 저장한 곳이 목록에서 사라지면 지워진 것처럼 보인다.
	 */
	@Transactional(readOnly = true)
	public WeekOutlookResponse weekOfMyPlaces(GetWeekOutlookCommand command) {
		LocalDate tonight = tonight();
		List<CandidatePlace> places = (command.memberId() != null) ? bookmarkPlaces(command.memberId()) : List.of();

		List<CompletableFuture<WeekOutlook>> futures = new ArrayList<>();
		for (CandidatePlace place : places) {
			LightCondition light = lightOf(place);
			futures.add(CompletableFuture.supplyAsync(
				() -> outlookOrEmpty(place, light, tonight, command.policy()), recommendTaskExecutor));
		}
		List<WeekOutlook> outlooks = futures.stream().map(CompletableFuture::join).toList();

		return WeekOutlookResponse.of(tonight, SELECTABLE_DAYS, command.policy(), outlooks, ZONE);
	}

	private WeekOutlook outlookOrEmpty(CandidatePlace place, LightCondition light, LocalDate tonight, RecommendationPolicy policy) {
		try {
			WeatherForecast forecast = weatherDomainService.getHourlyForecast(place.latitude(), place.longitude());
			return outlookOf(place, light, forecast, tonight, policy);
		} catch (WeatherException e) {
			log.warn("예보를 받지 못해 이번 주 밤을 비워 둡니다. place={}", place.name());
			return new WeekOutlook(place, light, List.of(), null, null, List.of());
		}
	}

	private WeekOutlook outlookOf(
		CandidatePlace place, LightCondition light, WeatherForecast forecast, LocalDate tonight, RecommendationPolicy policy
	) {
		// 길이 막혀 있는 밤은 뺀다. 통제 기간은 명소로 물었을 때만 있어서, 내 장소는 그 기간에도 평가한다
		List<NightAssessment> nights = nightRecommendationDomainService.assessNights(
			place.latitude(), place.longitude(), tonight, SELECTABLE_DAYS, ZONE, light, forecast, policy).stream()
			.filter(night -> !place.isClosedOn(night.date()))
			.toList();
		List<NightSky> skies = skiesOf(place.latitude(), place.longitude(), tonight, SELECTABLE_DAYS);
		return new WeekOutlook(place, light, nights, forecast.source(), forecast.issuedAt(), skies);
	}

	/** 한 자리에서 본 from부터 days 밤의 하늘. 날씨와 상관없는 은하수와 현상이다 */
	private List<NightSky> skiesOf(double latitude, double longitude, LocalDate from, int days) {
		Map<LocalDate, List<SkyEvent>> events = skyEventDomainService.findBetween(from, from.plusDays(days)).stream()
			.collect(Collectors.groupingBy(SkyEvent::night));
		return from.datesUntil(from.plusDays(days))
			.map(date -> nightSkyDomainService.nightSky(
				latitude, longitude, date, ZONE, events.getOrDefault(date, List.of())))
			.toList();
	}

	private List<SkyEvent> eventsOn(LocalDate date) {
		return skyEventDomainService.findBetween(date, date.plusDays(1));
	}

	/**
	 * 장소의 불빛 조건. 하늘 밝기와 둘레의 불빛은 좌표로 찾고, 직접 보이는 먼 불빛은 명소에 계산해 둔 값을 쓴다.
	 * 자료가 있는 범위 밖의 좌표는 모르는 채로 둔다.
	 */
	/**
	 * 지원 범위 밖의 출발지는 없는 것으로 본다. 해외에서 앱을 연 사람의 GPS가 출발지로 오는데, 그걸 400으로 막으면
	 * 추천 화면 전체가 열리지 않는다. 한국 안의 명소를 추천하는 일은 출발지와 상관없으므로 이동 시간만 뺀다.
	 */
	private GetNightRecommendationCommand withSupportedOrigin(GetNightRecommendationCommand command) {
		if (!command.hasOrigin()
			|| skyLightDomainService.isSupported(command.originLatitude(), command.originLongitude())) {
			return command;
		}
		return new GetNightRecommendationCommand(
			command.memberId(), command.date(), null, null, command.policy(), command.maxTravelMinutes(), command.detail());
	}

	private LightCondition lightOf(CandidatePlace place) {
		return skyLightDomainService.findSkyLight(place.latitude(), place.longitude())
			.map(sky -> new LightCondition(sky.skyBrightness(), sky.nearbyRadiance(), place.lightsInView(),
				skyLightDomainService.koreaRankOf(place.latitude(), place.longitude(), sky.skyBrightness())))
			.orElseGet(() -> new LightCondition(null, null, place.lightsInView()));
	}

	private LocalDate tonight() {
		return NightDates.tonight(clock);
	}

	/**
	 * 내 장소를 먼저 담고, 내 장소로 이미 들어간 명소는 기본 추천 명소에서 뺀다.
	 */
	private List<CandidatePlace> candidates(Long memberId) {
		List<CandidatePlace> candidates = new ArrayList<>();
		Set<Long> bookmarkedSpotIds = new HashSet<>();

		if (memberId != null) {
			for (CandidatePlace place : bookmarkPlaces(memberId)) {
				if (place.spotId() != null) {
					bookmarkedSpotIds.add(place.spotId());
				}
				candidates.add(place);
			}
		}

		// 기본 후보는 밤에 자유롭게 갈 수 있는 관측지뿐이다. 천문대 같은 체험 시설은 직접 저장했을 때만 평가한다
		for (ObservationSpot spot : observationSpotDomainService.findRecommendable()) {
			if (bookmarkedSpotIds.contains(spot.getId())) {
				continue;
			}
			candidates.add(new CandidatePlace(
				PlaceType.SPOT, spot.getId(), spot.getId(), spot.getTitle(), spot.getAddress(),
				spot.getLatitude(), spot.getLongitude(), guideOf(spot), spot.getLightsInView(), closedPeriodOf(spot),
				null, spot.getTagCodes()));
		}
		return candidates;
	}

	/**
	 * 명소 번호로 고른 한 곳. 목록에서 뺀(RETIRED) 명소는 없는 명소처럼 다룬다.
	 * 이번 주 응답은 안내를 싣지 않으므로 지연 로딩되는 링크와 영상을 읽지 않는다.
	 */
	private CandidatePlace spotPlace(Long spotId) {
		ObservationSpot spot = observationSpotDomainService.findActiveById(spotId);
		return new CandidatePlace(
			PlaceType.SPOT, spot.getId(), spot.getId(), spot.getTitle(), spot.getAddress(),
			spot.getLatitude(), spot.getLongitude(), null, spot.getLightsInView(), closedPeriodOf(spot),
			spot.getKind(), spot.getTagCodes());
	}

	/** 회원이 저장한 장소. 좌표가 없는 북마크는 평가할 수 없어 뺀다 */
	private List<CandidatePlace> bookmarkPlaces(Long memberId) {
		List<CandidatePlace> places = new ArrayList<>();
		for (Bookmark bookmark : bookmarkDomainService.findAllByMemberId(memberId)) {
			if (bookmark.getLatitude() == null || bookmark.getLongitude() == null) {
				continue;
			}
			Long spotId = (bookmark.getSpot() != null) ? bookmark.getSpot().getId() : null;
			places.add(new CandidatePlace(
				PlaceType.BOOKMARK, bookmark.getId(), spotId, bookmark.getName(), bookmark.getAddress(),
				bookmark.getLatitude(), bookmark.getLongitude(),
				bookmark.getSpot() != null ? guideOf(bookmark.getSpot()) : null,
				bookmark.getSpot() != null ? bookmark.getSpot().getLightsInView() : null,
				null, null,
				bookmark.getSpot() != null ? bookmark.getSpot().getTagCodes() : List.of()));
		}
		return places;
	}

	/** 그 밤들 내내 길이 막힌 명소 가운데 이동 시간 한도 안의 곳. 예보를 받지 않으므로 이동 추정만 계산한다 */
	private List<NightRecommendationResponse.ClosedPlace> closedPlaces(
		List<CandidatePlace> places, List<LocalDate> dates, GetNightRecommendationCommand command
	) {
		return places.stream()
			.filter(place -> dates.stream().allMatch(place::isClosedOn))
			.map(place -> Map.entry(place, Optional.ofNullable(nightRecommendationDomainService.travelTo(
				place, command.originLatitude(), command.originLongitude()))))
			.filter(entry -> nightRecommendationDomainService.isWithinReach(
				entry.getValue().orElse(null), command.maxTravelMinutes()))
			.sorted(Comparator.comparing(entry -> entry.getValue().map(TravelEstimate::minutes).orElse(0)))
			.map(entry -> NightRecommendationResponse.ClosedPlace.of(entry.getKey(), entry.getValue().orElse(null)))
			.toList();
	}

	private static ClosedPeriod closedPeriodOf(ObservationSpot spot) {
		if (spot.getClosedFrom() == null || spot.getClosedUntil() == null) {
			return null;
		}
		return new ClosedPeriod(
			spot.getClosedFrom(), spot.getClosedUntil(), spot.getClosureNoticeTitle(), spot.getClosureNoticeUrl());
	}

	private static PlaceGuide guideOf(ObservationSpot spot) {
		List<PlaceLink> links = spot.getLinks().stream()
			.map(link -> new PlaceLink(link.getTitle(), link.getUrl(), link.getImageUrl()))
			.toList();
		List<PlacePoint> points = spot.getPoints().stream()
			.map(point -> new PlacePoint(point.getName(), point.getAccess(), point.getLatitude(), point.getLongitude()))
			.toList();
		List<PlaceVideo> videos = spot.getVideos().stream()
			.map(video -> new PlaceVideo(
				video.getTitle(), video.getChannel(), video.getUrl(), video.getThumbnailUrl(), video.isShortForm()))
			.toList();
		return new PlaceGuide(
			spot.getViewpoint(), spot.getDescription(), spot.getGuide(), spot.getCaution(), links, points, videos,
			amenitiesOf(spot));
	}

	/** 세 항목이 모두 확인 못 함이면 편의 정보 자체를 싣지 않는다 */
	private static PlaceAmenities amenitiesOf(ObservationSpot spot) {
		String restroom = spot.getRestroomStatus() != RestroomStatus.UNKNOWN ? spot.getRestroomStatus().name() : null;
		String parking = spot.getParkingNote();
		String overnight = spot.getOvernightPolicy() != OvernightPolicy.UNKNOWN ? spot.getOvernightPolicy().name() : null;
		if (restroom == null && (parking == null || parking.isBlank()) && overnight == null) {
			return null;
		}
		LocalDate checkedOn = spot.getAmenitiesCheckedOn();
		return new PlaceAmenities(restroom, parking, overnight, checkedOn != null ? checkedOn.toString() : null);
	}

	/**
	 * 한 장소의 예보를 받아 평가한다. 예보를 받지 못한 장소는 전체를 실패시키지 않고 결과에서 뺀다.
	 */
	private Optional<PlaceRecommendation> evaluate(
		CandidatePlace place, LocalDate date, LightCondition light, GetNightRecommendationCommand command
	) {
		try {
			WeatherForecast forecast = weatherDomainService.getHourlyForecast(place.latitude(), place.longitude());
			return nightRecommendationDomainService.evaluate(
				place, date, ZONE, light, forecast,
				command.originLatitude(), command.originLongitude(), command.policy());
		} catch (WeatherException e) {
			log.warn("예보를 받지 못해 추천에서 뺍니다. place={}", place.name());
			return Optional.empty();
		}
	}

	/** 한 장소의 예보를 한 번 받아 길이 열린 밤을 모두 평가한다. 날짜순이고, 예보를 받지 못하면 비어 있다 */
	private List<PlaceRecommendation> evaluateNights(
		CandidatePlace place, List<LocalDate> dates, LightCondition light, GetNightRecommendationCommand command
	) {
		try {
			WeatherForecast forecast = weatherDomainService.getHourlyForecast(place.latitude(), place.longitude());
			return dates.stream()
				.filter(date -> !place.isClosedOn(date))
				.map(date -> nightRecommendationDomainService.evaluate(
					place, date, ZONE, light, forecast,
					command.originLatitude(), command.originLongitude(), command.policy()))
				.flatMap(Optional::stream)
				.toList();
		} catch (WeatherException e) {
			log.warn("예보를 받지 못해 추천에서 뺍니다. place={}", place.name());
			return List.of();
		}
	}
}
