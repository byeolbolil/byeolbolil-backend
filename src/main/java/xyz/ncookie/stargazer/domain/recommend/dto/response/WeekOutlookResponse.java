package xyz.ncookie.stargazer.domain.recommend.dto.response;

import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonInclude;

import io.swagger.v3.oas.annotations.media.Schema;
import xyz.ncookie.stargazer.domain.recommend.dto.response.NightRecommendationResponse.Hour;
import xyz.ncookie.stargazer.domain.recommend.dto.response.NightRecommendationResponse.Moon;
import xyz.ncookie.stargazer.domain.recommend.dto.response.NightRecommendationResponse.Window;
import xyz.ncookie.stargazer.domain.recommend.model.CandidatePlace;
import xyz.ncookie.stargazer.domain.recommend.model.NightAssessment;
import xyz.ncookie.stargazer.domain.recommend.model.NightSky;
import xyz.ncookie.stargazer.domain.recommend.model.RecommendationPolicy;
import xyz.ncookie.stargazer.domain.recommend.model.WeekOutlook;

@JsonInclude(JsonInclude.Include.NON_NULL)
@Schema(description = "장소별 이번 주 밤. 오늘 밤부터 7일을 본다")
public record WeekOutlookResponse(

	@Schema(description = "오늘 밤의 날짜. 새벽 4시 전에는 전날이다", example = "2026-11-25")
	String startDate,

	@Schema(description = "볼 수 있는 밤의 날짜. startDate부터 7일이다")
	List<String> dates,

	@Schema(description = "평가에 쓴 기준")
	Criteria criteria,

	@Schema(description = "장소별 결과. 명소 번호나 좌표로 물으면 그 장소 하나, 내 장소를 물으면 저장한 순서대로다")
	List<Place> places
) {

	public static WeekOutlookResponse of(
		LocalDate startDate, int days, RecommendationPolicy policy, List<WeekOutlook> outlooks, ZoneId zone
	) {
		return new WeekOutlookResponse(
			startDate.toString(),
			startDate.datesUntil(startDate.plusDays(days)).map(LocalDate::toString).toList(),
			new Criteria(policy.minClearHours(), policy.preferBefore().format(DateTimeFormatter.ofPattern("HH:mm"))),
			outlooks.stream().map(outlook -> Place.of(outlook, zone)).toList()
		);
	}

	@Schema(description = "평가에 쓴 기준. 이동 시간은 보지 않으므로 한도가 없다")
	public record Criteria(
		@Schema(description = "'별 보기 아주 좋아요'가 되는 맑은 시간", example = "3")
		int minClearHours,
		@Schema(description = "이 시각 전에 맑은 시간을 우선", example = "02:00")
		String preferBefore
	) {}

	@JsonInclude(JsonInclude.Include.NON_NULL)
	@Schema(description = "장소 하나의 이번 주")
	public record Place(
		@Schema(description = "명소 번호로 물었으면 SPOT, 내 장소면 BOOKMARK. 좌표로 물은 위치에서는 빠진다")
		String type,
		@Schema(description = "SPOT이면 명소 ID, BOOKMARK면 북마크 ID. 좌표로 물은 위치에서는 빠진다")
		Long id,
		@Schema(description = "명소이거나 명소를 저장한 북마크일 때 그 명소의 ID")
		Long spotId,
		@Schema(description = "좌표로 물은 위치에서는 빠진다")
		String name,
		String address,
		@Schema(description = "명소 번호로 물었을 때 명소의 종류. OPEN_SITE 또는 FACILITY")
		String kind,
		@Schema(description = "명소 번호로 물었을 때 올겨울 길이 막히는 첫날. 통제가 없는 명소면 빠진다", example = "2026-11-30")
		String closedFrom,
		@Schema(description = "길이 막히는 마지막 날. 이 기간의 밤은 nights에서 빠진다", example = "2027-04-01")
		String closedUntil,
		@Schema(description = "올겨울 통제를 알린 공지. 통제 기간이 있어도 공지를 찾지 못해 예년 날짜로 잡은 곳이면 빠진다")
		NightRecommendationResponse.Notice closureNotice,
		double latitude,
		double longitude,
		@Schema(description = "명소의 성격 태그 코드. 글자순이고, 태그가 없는 명소와 명소가 아닌 위치에서는 빈 배열이다. "
			+ "DATE, PHOTO, NIGHT_VIEW, CAMPING, SEA, EASY_ACCESS")
		List<String> tags,

		@Schema(description = "하늘 전체의 인공 밝기가 자연 밤하늘의 몇 배인지(ALR). 자료가 없는 곳이면 빠진다", example = "3.99")
		Double skyBrightness,
		@Schema(description = "하늘 밝기로 나눈 등급. NATURAL, DARK, RURAL, SUBURBAN, URBAN. 자료가 없는 곳이면 빠진다")
		String skyClass,
		@Schema(description = "하늘 밝기가 남한 땅에서 몇 번째 칸으로 어두운지(1~100). 1이면 가장 어두운 1% 안이다. 자료가 없는 곳이면 빠진다", example = "21")
		Integer skyRank,
		@Schema(description = "장소의 하늘을 국내 순위로 나눈 세 단계. DARKEST 국내 상위 20%, DARKER 상위 40%, OTHER 그 밖. "
			+ "둘레가 밝거나 지형 너머의 불빛이 많으면 내린다. 자료가 없는 곳이면 빠진다", example = "DARKER")
		String skyGrade,
		@Schema(description = "예보 출처. OPEN_METEO 또는 MET_NORWAY. 예보를 받지 못했으면 빠진다")
		String forecastSource,
		@Schema(description = "예보가 만들어진 시각. 모르면 빠진다")
		String forecastIssuedAt,

		@Schema(description = "날짜순의 밤. 예보가 닿지 않는 밤과 길이 막혀 있는 밤은 빠지고, 예보를 받지 못한 장소는 빈 배열이다")
		List<Night> nights
	) {
		static Place of(WeekOutlook outlook, ZoneId zone) {
			CandidatePlace place = outlook.place();
			return new Place(
				place.type() != null ? place.type().name() : null,
				place.id(),
				place.spotId(),
				place.name(),
				place.address(),
				place.kind() != null ? place.kind().name() : null,
				place.closed() != null ? place.closed().from().toString() : null,
				place.closed() != null ? place.closed().until().toString() : null,
				NightRecommendationResponse.Notice.of(place.closed()),
				place.latitude(),
				place.longitude(),
				place.tags(),
				SkyValues.brightness(outlook.light()),
				SkyValues.className(outlook.light()),
				SkyValues.rank(outlook.light()),
				SkyValues.gradeName(outlook.light()),
				outlook.forecastSource() != null ? outlook.forecastSource().name() : null,
				outlook.forecastIssuedAt() != null
					? outlook.forecastIssuedAt().atZone(zone).format(DateTimeFormatter.ISO_OFFSET_DATE_TIME)
					: null,
				outlook.nights().stream().map(night -> Night.of(night, outlook.skyOn(night.date()), zone)).toList()
			);
		}
	}

	@JsonInclude(JsonInclude.Include.NON_NULL)
	@Schema(description = "하룻밤의 평가. 밤 추천의 장소 항목과 같은 값이다")
	public record Night(
		@Schema(description = "밤이 시작하는 날짜", example = "2026-11-25")
		String date,
		@Schema(description = "추천 등급. STRONG, GOOD, MAYBE, NO")
		String level,
		@Schema(description = "밤 패턴. CLEAR_ALL_NIGHT, CLEAR_EARLY, CLEARS_LATE, CLEARS_AGAIN, BRIEF_CLEAR, CLOUDY_ALL_NIGHT")
		String pattern,
		@Schema(description = "주의 사항. CLOUDY_REST, CLEARS_LATE, BRIGHT_MOON, CITY_LIGHTS, DEW")
		List<String> notes,
		@Schema(description = "추천 시간대. 맑은 시간이 없으면 빠진다")
		Window bestWindow,
		@Schema(description = "보름달을 1로 본 그 밤의 달 밝기", example = "0.09")
		double moonBrightness,
		@Schema(description = "그 밤의 달 모양과 뜨고 지는 시각")
		Moon moon,
		@Schema(description = "은하수 중심이 보이는 시간. 날씨는 보지 않는다. 그 밤에 뜨지 않으면 빠진다")
		NightSkyViews.MilkyWay milkyWay,
		@Schema(description = "그 밤을 보라고 권하는 천문 현상과 이 장소에서 보이는 구간. 없으면 빠진다")
		@JsonInclude(JsonInclude.Include.NON_EMPTY)
		List<NightSkyViews.Event> events,
		@Schema(description = "해가 진 뒤부터 뜨기 전까지의 시간별 조건. 오늘 밤은 이미 지난 시간이 빠진다")
		List<Hour> hours
	) {
		static Night of(NightAssessment night, NightSky sky, ZoneId zone) {
			return new Night(
				night.date().toString(),
				night.level().name(),
				night.pattern().name(),
				night.notes().stream().map(Enum::name).toList(),
				night.bestWindow() != null ? Window.of(night.bestWindow(), zone) : null,
				NightRecommendationResponse.Place.moonBrightness(night),
				Moon.of(night.moon(), zone),
				NightSkyViews.milkyWayOf(sky, zone),
				NightSkyViews.eventsOf(sky, zone),
				night.hours().stream().map(hour -> Hour.of(hour, zone)).toList()
			);
		}
	}
}
