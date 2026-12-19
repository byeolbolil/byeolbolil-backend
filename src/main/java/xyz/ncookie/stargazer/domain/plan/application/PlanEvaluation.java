package xyz.ncookie.stargazer.domain.plan.application;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

import xyz.ncookie.stargazer.domain.plan.model.PlanOutlook;
import xyz.ncookie.stargazer.domain.recommend.dto.response.NightRecommendationResponse;
import xyz.ncookie.stargazer.domain.recommend.dto.response.PlaceSky;
import xyz.ncookie.stargazer.domain.recommend.dto.response.WeekOutlookResponse;
import xyz.ncookie.stargazer.domain.recommend.model.RecommendationLevel;
import xyz.ncookie.stargazer.domain.recommend.model.TravelEstimate;
import xyz.ncookie.stargazer.global.time.NightDates;

/**
 * 계획한 곳의 이번 주를 /week와 같은 평가로 본 결과.
 *
 * @param night  계획한 밤. 예보를 받지 못했거나 길이 막힌 밤이면 null
 * @param closed 계획한 밤에 그 명소의 길이 막혀 있는지
 * @param week   같은 곳의 다른 밤까지 모두. 예보를 받지 못했으면 빈 목록이다
 * @param travel 출발지가 있을 때의 이동 추정. 없으면 null
 * @param sky    계획한 곳의 하늘 값. 예보와 상관없어서 예보를 받지 못했어도 있다. 자료가 없는 곳이면 값이 모두 null이다
 */
record PlanEvaluation(
	LocalDate date,
	WeekOutlookResponse.Night night,
	boolean closed,
	List<WeekOutlookResponse.Night> week,
	TravelEstimate travel,
	PlaceSky sky
) {

	/** 맑은 시간이 없는 밤은 어두운 시간 끝, 그것도 없으면 다음 날 새벽 4시(NightDates의 밤 경계)를 밤의 끝으로 본다 */
	private static final Duration HOUR = Duration.ofHours(1);

	static PlanEvaluation unavailable(LocalDate date, TravelEstimate travel, PlaceSky sky) {
		return new PlanEvaluation(date, null, false, List.of(), travel, sky);
	}

	RecommendationLevel level() {
		return night != null ? RecommendationLevel.valueOf(night.level()) : null;
	}

	Instant windowStart() {
		return night != null && night.bestWindow() != null ? parse(night.bestWindow().start()) : null;
	}

	/** 출발지에서 맑은 시간 시작에 닿으려면 떠날 때 */
	Instant departAt() {
		Instant start = windowStart();
		return start != null && travel != null ? start.minus(Duration.ofMinutes(travel.minutes())) : null;
	}

	/** 이 뒤로는 계획을 알리지 않는 때. 맑은 시간 끝, 없으면 어두운 시간 끝 */
	Instant nightEnd() {
		if (night != null && night.bestWindow() != null) {
			return parse(night.bestWindow().end());
		}
		if (night != null) {
			Optional<Instant> lastDark = night.hours().stream()
				.filter(NightRecommendationResponse.Hour::dark)
				.map(hour -> parse(hour.time()))
				.max(Comparator.naturalOrder());
			if (lastDark.isPresent()) {
				return lastDark.get().plus(HOUR);
			}
		}
		return date.plusDays(1).atTime(NightDates.NIGHT_ROLLOVER_HOUR, 0).atZone(NightDates.ZONE).toInstant();
	}

	/** 같은 곳에서 계획한 밤보다 등급이 높은 밤. 날짜순이다 */
	List<WeekOutlookResponse.Night> betterNights() {
		RecommendationLevel current = level() != null ? level() : RecommendationLevel.NO;
		return week.stream()
			.filter(other -> !other.date().equals(date.toString()))
			.filter(other -> RecommendationLevel.valueOf(other.level()).isAbove(current))
			.toList();
	}

	/** 더 좋은 밤 가운데 가장 좋은 밤. 같으면 이른 밤 */
	Optional<LocalDate> bestOtherNight() {
		return betterNights().stream()
			.max(Comparator.comparing((WeekOutlookResponse.Night other) -> RecommendationLevel.valueOf(other.level()))
				.thenComparing(WeekOutlookResponse.Night::date, Comparator.reverseOrder()))
			.map(other -> LocalDate.parse(other.date()));
	}

	Optional<PlanOutlook> outlook() {
		if (night == null) {
			return Optional.empty();
		}
		return Optional.of(new PlanOutlook(level(), windowStart(), nightEnd(), bestOtherNight().orElse(null),
			departAt()));
	}

	private static Instant parse(String time) {
		return OffsetDateTime.parse(time).toInstant();
	}
}
