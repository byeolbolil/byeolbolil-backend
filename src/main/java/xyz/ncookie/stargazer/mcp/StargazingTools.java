package xyz.ncookie.stargazer.mcp;

import java.time.LocalDate;
import java.util.List;
import java.util.stream.IntStream;

import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.ai.mcp.annotation.McpToolParam;
import org.springframework.stereotype.Component;

import io.modelcontextprotocol.spec.McpSchema.CallToolResult;
import lombok.RequiredArgsConstructor;
import xyz.ncookie.stargazer.domain.geocode.application.GeocodeApplicationService;
import xyz.ncookie.stargazer.domain.recommend.application.NightRecommendationApplicationService;
import xyz.ncookie.stargazer.domain.recommend.application.dto.GetNightRecommendationCommand;
import xyz.ncookie.stargazer.domain.recommend.application.dto.GetSkyCommand;
import xyz.ncookie.stargazer.domain.recommend.application.dto.GetSkyEventsCommand;
import xyz.ncookie.stargazer.domain.recommend.application.dto.GetWeekOutlookCommand;
import xyz.ncookie.stargazer.domain.recommend.dto.request.GetNightRecommendationRequest;
import xyz.ncookie.stargazer.domain.recommend.dto.request.GetSkyEventsRequest;
import xyz.ncookie.stargazer.domain.recommend.dto.request.GetSkyRequest;
import xyz.ncookie.stargazer.domain.recommend.dto.request.GetWeekOutlookRequest;
import xyz.ncookie.stargazer.domain.recommend.dto.response.BestNightsResponse;
import xyz.ncookie.stargazer.domain.recommend.dto.response.NightRecommendationResponse;
import xyz.ncookie.stargazer.domain.recommend.dto.response.SkyEventsResponse;
import xyz.ncookie.stargazer.domain.recommend.dto.response.SkyResponse;
import xyz.ncookie.stargazer.domain.recommend.dto.response.WeekOutlookResponse;
import xyz.ncookie.stargazer.domain.recommend.model.RecommendationLevel;
import xyz.ncookie.stargazer.domain.spot.application.ObservationSpotApplicationService;
import xyz.ncookie.stargazer.domain.spot.application.dto.SearchObservationSpotsCommand;
import xyz.ncookie.stargazer.domain.spot.dto.request.SearchObservationSpotsRequest;
import xyz.ncookie.stargazer.domain.spot.dto.response.ObservationSpotResponse;
import xyz.ncookie.stargazer.domain.spot.entity.SpotKind;
import xyz.ncookie.stargazer.mcp.dto.MoonView;
import xyz.ncookie.stargazer.mcp.dto.RecommendSpotsResult;
import xyz.ncookie.stargazer.mcp.dto.SkyBrightnessResult;
import xyz.ncookie.stargazer.mcp.dto.SkyEventsResult;
import xyz.ncookie.stargazer.mcp.dto.SpotSearchResult;
import xyz.ncookie.stargazer.mcp.dto.WeekOutlookResult;

/**
 * MCP 도구들. 컨트롤러와 같은 자리의 두 번째 입구라서, REST의 요청 레코드를 만들어 같은 규칙으로 검사하고 Application
 * 서비스를 로그인하지 않은 사람으로 부른다. 여기서는 결과의 모양만 만든다.
 *
 * 도구의 인자 이름은 메서드 매개변수의 이름에서 나온다(Spring AI는 이름을 따로 정하는 속성이 없다). 그래서 매개변수를
 * 도구 인자의 이름인 snake_case로 적는다. 설명은 모델이 읽으므로 영어로, 결과의 글(등급 이름, 명소 소개)은 한국어로 둔다.
 */
@Component
@RequiredArgsConstructor
public class StargazingTools {

	static final String RECOMMEND = "recommend_stargazing_spots";
	static final String WEEK_OUTLOOK = "get_week_outlook";
	static final String SEARCH_SPOTS = "search_spots";
	static final String SKY_BRIGHTNESS = "get_sky_brightness";
	static final String SKY_EVENTS = "get_upcoming_sky_events";

	static final int DEFAULT_LIMIT = 5;
	static final int MAX_LIMIT = 10;
	/** 나갈 만한 밤이 없을 때 그래도 간다면 볼 곳의 최대 수. 쉬라는 안내가 먼저라 짧게 둔다 */
	static final int SKIP_LIMIT = 3;

	private static final String RATING = " Show each grade as its rating stars together with the full levelLabel, for "
		+ "example \"★★☆ 별 보기 좋아요\", never a shortened label such as \"좋아요\". The scale is three stars, given once "
		+ "in ratingScale, and matches what the website shows.";

	private static final String MOON = " Describe the moon in everyday words, for example \"보름에 가까워 달이 밝아요\", "
		+ "never as a percentage.";

	private static final String COMMON = " Covers South Korea only. A night is named by the date of the evening it starts. "
		+ "Forecasts change, so include each result's url in your answer as the place to check the latest forecast, "
		+ "map, cloud timeline and directions.";

	private final NightRecommendationApplicationService nightRecommendationApplicationService;
	private final ObservationSpotApplicationService observationSpotApplicationService;
	private final GeocodeApplicationService geocodeApplicationService;
	private final McpToolSupport support;
	private final SiteLinks links;

	@McpTool(
		name = RECOMMEND,
		title = "Where to go stargazing",
		description = "Answers where to go stargazing. Use it whenever the user asks for places, spots or a "
			+ "recommendation, including near a city or region (\"이번 주 대전 근처 별 보러 갈 만한 곳\"). Ranks curated "
			+ "stargazing spots in South Korea, best first, from the hourly cloud forecast, darkness hours, moon and "
			+ "light pollution. For one night send date only. When the user is open to several nights (this week, "
			+ "the weekend, sometime soon) also send end_date: each place then comes with its own best night in date. "
			+ "If the result has skip, none of those nights is worth a trip: say that first, in the tone of waiting "
			+ "for a better chance, give the next chance from skip, and mention the places only briefly as an "
			+ "option for someone who still wants to go. Do not present them as recommendations. "
			+ "Each place has a level (STRONG, GOOD, MAYBE, NO) "
			+ "with a Korean label, the best clear time window, sky darkness grade, moon, Milky Way core visibility "
			+ "and meteor showers or eclipses that night. Distance does not affect the ranking, so for places near a city or region send its "
			+ "coordinates as origin together with max_travel_minutes (90 unless the user says otherwise). If no area "
			+ "is named, use the user's usual departure location as origin when known; otherwise ask once where they "
			+ "would leave from." + RATING + MOON + COMMON,
		annotations = @McpTool.McpAnnotations(
			title = "Where to go stargazing",
			readOnlyHint = true, destructiveHint = false, idempotentHint = true, openWorldHint = true),
		metaProvider = ResultCard.ToolMeta.class
	)
	public CallToolResult recommendStargazingSpots(
		@McpToolParam(required = false, description = "Evening the night starts, yyyy-MM-dd (Korea time). "
			+ "Tonight through six days ahead. Default tonight. With end_date, the first evening to consider.")
		String date,
		@McpToolParam(required = false, description = "Last evening to consider, yyyy-MM-dd, inclusive. Send it when "
			+ "the user is open to several nights. Weeks run Monday to Sunday: this week (이번 주) and this weekend "
			+ "end on the coming Sunday, even if the forecast reaches further; next week (다음 주) starts on the Monday after it. "
			+ "Dates past the forecast are cut to the last forecast night.")
		String end_date,
		@McpToolParam(required = false, description = "Latitude of the departure point, or of the city or "
			+ "region the user wants to be near. Send together with origin_longitude.")
		Double origin_latitude,
		@McpToolParam(required = false, description = "Longitude of the same point. Send together with "
			+ "origin_latitude.")
		Double origin_longitude,
		@McpToolParam(required = false, description = "Leave out places farther than this many minutes by car. "
			+ "Only used with an origin. Use 90 for near a city or region.")
		Integer max_travel_minutes,
		@McpToolParam(required = false, description = "Number of places to return, 1 to 10. Default 5.")
		Integer limit
	) {
		return support.run(RECOMMEND, () -> {
			LocalDate night = support.date(date);
			LocalDate lastNight = support.date(end_date);
			int size = limit != null ? limit : DEFAULT_LIMIT;
			support.require(size >= 1 && size <= MAX_LIMIT, "장소 수는 1에서 10 사이여야 합니다.");
			GetNightRecommendationRequest request = support.validated(new GetNightRecommendationRequest(
				origin_latitude, origin_longitude, null, null, max_travel_minutes, true));

			GetNightRecommendationCommand command = GetNightRecommendationCommand.from(null, night, request);
			return lastNight != null
				? bestNightsResult(nightRecommendationApplicationService.recommendBestNights(command, lastNight), size)
				: recommendResult(nightRecommendationApplicationService.recommend(command), size);
		});
	}

	@McpTool(
		name = WEEK_OUTLOOK,
		title = "Seven-night outlook for one place",
		description = "Evaluates tonight and the next six nights for one place the user has already chosen: a curated "
			+ "spot by spot_id (find it with search_spots) or an exact point by latitude and longitude. It does not "
			+ "suggest places. When the user asks where to go, even near a city or this week, call "
			+ "recommend_stargazing_spots instead, and never send a city's or the user's own coordinates here unless "
			+ "they ask about the sky at that very place. Nights when a spot's road is closed for winter are left out." + RATING + MOON + COMMON,
		annotations = @McpTool.McpAnnotations(
			title = "Seven-night outlook for one place",
			readOnlyHint = true, destructiveHint = false, idempotentHint = true, openWorldHint = true),
		metaProvider = ResultCard.ToolMeta.class
	)
	public CallToolResult getWeekOutlook(
		@McpToolParam(required = false, description = "Spot id from search_spots or recommend_stargazing_spots. "
			+ "Do not send with latitude and longitude.")
		Long spot_id,
		@McpToolParam(required = false, description = "Latitude of the exact point the user asked about. "
			+ "Send together with longitude.")
		Double latitude,
		@McpToolParam(required = false, description = "Longitude of the exact point the user asked about. "
			+ "Send together with latitude.")
		Double longitude
	) {
		return support.run(WEEK_OUTLOOK, () -> {
			GetWeekOutlookRequest request = support.validated(
				new GetWeekOutlookRequest(spot_id, latitude, longitude, null, null));
			WeekOutlookResponse response = nightRecommendationApplicationService.weekAt(
				GetWeekOutlookCommand.forLocation(request));
			return weekResult(response.places().get(0));
		});
	}

	@McpTool(
		name = SEARCH_SPOTS,
		title = "Find curated stargazing spots",
		description = "Finds stargazing spots curated by 별볼일 by name or region in Korean, for example 안반데기 or "
			+ "강원 or 제주. Every word must appear in the spot's name or address. Returns spot ids for "
			+ "get_week_outlook. kind OPEN_SITE (default) is free night access such as passes, parking lots and "
			+ "lookouts; FACILITY is observatories and science museums with programs and opening hours. "
			+ "This is not a general place search." + COMMON,
		annotations = @McpTool.McpAnnotations(
			title = "Find curated stargazing spots",
			readOnlyHint = true, destructiveHint = false, idempotentHint = true, openWorldHint = false)
	)
	public CallToolResult searchSpots(
		@McpToolParam(description = "Name or region text in Korean, for example 안반데기 or 강원 평창.")
		String query,
		@McpToolParam(required = false, description = "OPEN_SITE (default) or FACILITY.")
		String kind,
		@McpToolParam(required = false, description = "Maximum number of spots, 1 to 20. Default 20.")
		Integer limit
	) {
		return support.run(SEARCH_SPOTS, () -> {
			SearchObservationSpotsRequest request = support.validated(
				new SearchObservationSpotsRequest(query, kindOf(kind), limit));
			SearchObservationSpotsCommand command = SearchObservationSpotsCommand.from(request);
			List<SpotSearchResult.Spot> spots = observationSpotApplicationService.searchSpots(command).stream()
				.map(this::spotOf)
				.toList();
			return new SpotSearchResult(query.trim(), command.kind().name(), spots);
		});
	}

	@McpTool(
		name = SKY_BRIGHTNESS,
		title = "Light pollution at a point",
		description = "Returns how bright the night sky is at a point from light pollution, without weather. "
			+ "Works anywhere between latitudes 70 S and 80 N. "
			+ "Use it to check any place in the world, including places you found elsewhere, before calling it dark. "
			+ "skyBrightness is the artificial all-sky brightness as a multiple of the natural sky; skyClass is "
			+ "NATURAL (close to a natural sky), DARK (lights only toward the horizon), RURAL (the Milky Way is "
			+ "visible but glow spreads over parts of the sky), SUBURBAN (the Milky Way is not visible) or URBAN "
			+ "(too bright for the eyes to adapt to the dark); skyRank is the rank from 1 (darkest "
			+ "1%) to 100 within the country: among South Korean land when skyRankCountry is absent, otherwise "
			+ "within the country named in skyRankCountry (Korean name), and absent at sea, in Antarctica and in "
			+ "very small countries; litSurroundings is true when street and building lights "
			+ "within 1 km make the spot bright. lightsInView (South Korean land only) is a rough index of distant "
			+ "lights seen directly over the terrain within about 300 m of the point, for describing the view only: "
			+ "median and max over the area, and view DIRECT (city lights in plain view from most of it), PARTIAL "
			+ "(from some spots in it) or NONE (mostly hidden). supported is false outside the area around South Korea: "
			+ "there only the sky brightness is known, and the other tools (forecast, nights, spots) cannot be used "
			+ "for that point.",
		annotations = @McpTool.McpAnnotations(
			title = "Light pollution at a point",
			readOnlyHint = true, destructiveHint = false, idempotentHint = true, openWorldHint = false)
	)
	public CallToolResult getSkyBrightness(
		@McpToolParam(description = "Latitude.")
		Double latitude,
		@McpToolParam(description = "Longitude.")
		Double longitude
	) {
		return support.run(SKY_BRIGHTNESS, () -> {
			GetSkyRequest request = support.validated(new GetSkyRequest(latitude, longitude));
			SkyResponse sky = nightRecommendationApplicationService.skyAt(GetSkyCommand.from(request));
			return new SkyBrightnessResult(sky.latitude(), sky.longitude(), sky.skyBrightness(), sky.skyClass(),
				sky.skyRank(), sky.skyRankCountry(), sky.litSurroundings(), sky.lightsInView(), sky.supported(),
				links.point(sky.latitude(), sky.longitude(), null));
		});
	}

	@McpTool(
		name = SKY_EVENTS,
		title = "Upcoming meteor showers and lunar eclipses",
		description = "Lists upcoming meteor showers and lunar eclipses from tonight, by the night the Korea "
			+ "Astronomy and Space Science Institute recommends watching. With latitude and longitude it adds when "
			+ "the radiant or the eclipse is visible from there and that night's moon. No weather; for nights "
			+ "marked withinForecast, call recommend_stargazing_spots with that date." + COMMON,
		annotations = @McpTool.McpAnnotations(
			title = "Upcoming meteor showers and lunar eclipses",
			readOnlyHint = true, destructiveHint = false, idempotentHint = true, openWorldHint = false)
	)
	public CallToolResult getUpcomingSkyEvents(
		@McpToolParam(required = false, description = "Latitude of the viewing place. Send together with longitude.")
		Double latitude,
		@McpToolParam(required = false, description = "Longitude of the viewing place. Send together with latitude.")
		Double longitude
	) {
		return support.run(SKY_EVENTS, () -> {
			GetSkyEventsRequest request = support.validated(new GetSkyEventsRequest(latitude, longitude));
			SkyEventsResponse response = nightRecommendationApplicationService.eventsAt(
				GetSkyEventsCommand.from(request));
			List<SkyEventsResult.Item> items = response.events().stream()
				.map(item -> new SkyEventsResult.Item(item.night(), item.withinForecast(), item.event(),
					MoonView.of(item.moon())))
				.toList();
			return new SkyEventsResult(response.startDate(), response.latitude(), response.longitude(), items,
				links.home());
		});
	}

	// ---- 결과 모양 ----

	private RecommendSpotsResult recommendResult(NightRecommendationResponse response, int size) {
		LocalDate night = LocalDate.parse(response.date());
		List<NightRecommendationResponse.Place> top = response.places().stream().limit(size).toList();
		NightRecommendationResponse.Place first = top.isEmpty() ? null : top.get(0);
		List<RecommendSpotsResult.Place> places = IntStream.range(0, top.size())
			.mapToObj(index -> placeOf(index + 1, null, top.get(index), night))
			.toList();
		return new RecommendSpotsResult(
			response.date(),
			null,
			null,
			response.candidateCount(),
			response.evaluatedCount(),
			response.excludedByTravelCount(),
			first != null ? first.forecastSource() : null,
			first != null ? first.forecastIssuedAt() : null,
			LevelRating.SCALE,
			places,
			closedOf(response.closedPlaces()),
			links.home()
		);
	}

	private RecommendSpotsResult bestNightsResult(BestNightsResponse response, int size) {
		// 나갈 만한 밤이 없으면 그나마 나은 곳만 몇 곳 준다. 밤새 흐린 곳까지 늘어놓으면 추천으로 읽힌다
		boolean skip = response.skip() != null;
		List<BestNightsResponse.Pick> top = response.picks().stream()
			.filter(pick -> !skip || levelOf(pick.place().level()) != RecommendationLevel.NO)
			.limit(skip ? Math.min(size, SKIP_LIMIT) : size)
			.toList();
		NightRecommendationResponse.Place first = top.isEmpty() ? null : top.get(0).place();
		List<RecommendSpotsResult.Place> places = IntStream.range(0, top.size())
			.mapToObj(index -> placeOf(index + 1, top.get(index).date(), top.get(index).place(),
				LocalDate.parse(top.get(index).date())))
			.toList();
		return new RecommendSpotsResult(
			response.startDate(),
			response.endDate(),
			skip ? SkipAdvice.of(response.skip()) : null,
			response.candidateCount(),
			response.evaluatedCount(),
			response.excludedByTravelCount(),
			first != null ? first.forecastSource() : null,
			first != null ? first.forecastIssuedAt() : null,
			LevelRating.SCALE,
			places,
			closedOf(response.closedPlaces()),
			links.home()
		);
	}

	private static List<RecommendSpotsResult.ClosedPlace> closedOf(List<NightRecommendationResponse.ClosedPlace> places) {
		return places.stream()
			.map(place -> new RecommendSpotsResult.ClosedPlace(place.name(), place.closedFrom(), place.closedUntil()))
			.toList();
	}

	/**
	 * @param bestDate 여러 밤을 물었을 때 결과에 적을 그 장소의 밤. 하룻밤이면 null
	 * @param night    웹 화면 주소에 넣을 밤
	 */
	private RecommendSpotsResult.Place placeOf(
		int rank, String bestDate, NightRecommendationResponse.Place place, LocalDate night
	) {
		return new RecommendSpotsResult.Place(
			rank,
			bestDate,
			place.spotId(),
			place.name(),
			place.address(),
			place.viewpoint(),
			place.description(),
			place.caution(),
			place.level(),
			levelOf(place.level()).label(),
			levelOf(place.level()).stars(),
			LevelRating.rating(levelOf(place.level())),
			place.pattern(),
			place.notes(),
			place.bestWindow(),
			place.travel(),
			place.skyGrade(),
			place.skyRank(),
			MoonView.of(place.moon()),
			place.milkyWay(),
			place.events(),
			place.spotId() != null
				? links.spot(place.spotId(), night)
				: links.point(place.latitude(), place.longitude(), night)
		);
	}

	private WeekOutlookResult weekResult(WeekOutlookResponse.Place place) {
		List<WeekOutlookResult.Night> nights = place.nights().stream()
			.map(night -> new WeekOutlookResult.Night(
				night.date(),
				night.level(),
				levelOf(night.level()).label(),
				levelOf(night.level()).stars(),
				LevelRating.rating(levelOf(night.level())),
				night.pattern(),
				night.notes(),
				night.bestWindow(),
				MoonView.of(night.moon()),
				night.milkyWay(),
				night.events(),
				urlOf(place, LocalDate.parse(night.date()))))
			.toList();
		return new WeekOutlookResult(
			place.spotId(),
			place.name(),
			place.address(),
			place.spotId() != null ? null
				: geocodeApplicationService.areaNameIfAvailable(place.latitude(), place.longitude()).orElse(null),
			place.kind(),
			place.latitude(),
			place.longitude(),
			place.skyGrade(),
			place.skyRank(),
			place.closedFrom(),
			place.closedUntil(),
			place.forecastSource(),
			place.forecastIssuedAt(),
			LevelRating.SCALE,
			nights,
			urlOf(place, null)
		);
	}

	private String urlOf(WeekOutlookResponse.Place place, LocalDate date) {
		return place.spotId() != null
			? links.spot(place.spotId(), date)
			: links.point(place.latitude(), place.longitude(), date);
	}

	private SpotSearchResult.Spot spotOf(ObservationSpotResponse spot) {
		return new SpotSearchResult.Spot(spot.id(), spot.title(), spot.address(), spot.kind(), spot.tags(),
			spot.description(), links.spot(spot.id(), null));
	}

	private SpotKind kindOf(String kind) {
		if (kind == null || kind.isBlank()) {
			return null;
		}
		try {
			return SpotKind.valueOf(kind.trim().toUpperCase(java.util.Locale.ROOT));
		} catch (IllegalArgumentException e) {
			support.require(false, "명소 종류는 OPEN_SITE나 FACILITY여야 합니다.");
			return null;
		}
	}

	private static RecommendationLevel levelOf(String level) {
		return RecommendationLevel.valueOf(level);
	}
}
