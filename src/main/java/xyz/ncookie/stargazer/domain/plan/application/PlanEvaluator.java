package xyz.ncookie.stargazer.domain.plan.application;

import java.time.LocalDate;
import java.util.List;

import org.springframework.stereotype.Component;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import xyz.ncookie.stargazer.domain.plan.dto.response.PlanResponse;
import xyz.ncookie.stargazer.domain.plan.model.PlanOrigin;
import xyz.ncookie.stargazer.domain.plan.model.PlannedPlace;
import xyz.ncookie.stargazer.domain.recommend.application.NightRecommendationApplicationService;
import xyz.ncookie.stargazer.domain.recommend.application.dto.GetNightRecommendationCommand;
import xyz.ncookie.stargazer.domain.recommend.application.dto.GetWeekOutlookCommand;
import xyz.ncookie.stargazer.domain.recommend.domain.NightRecommendationDomainService;
import xyz.ncookie.stargazer.domain.recommend.dto.response.NightRecommendationResponse;
import xyz.ncookie.stargazer.domain.recommend.dto.response.PlaceSky;
import xyz.ncookie.stargazer.domain.recommend.dto.response.WeekOutlookResponse;
import xyz.ncookie.stargazer.domain.recommend.model.CandidatePlace;
import xyz.ncookie.stargazer.domain.recommend.model.RecommendationLevel;
import xyz.ncookie.stargazer.domain.recommend.model.RecommendationPolicy;
import xyz.ncookie.stargazer.domain.recommend.model.TravelEstimate;
import xyz.ncookie.stargazer.global.exception.BaseException;

/**
 * 계획의 밤을 화면과 같은 평가로 본다. 한 장소의 이번 주(/week)와 하룻밤 추천(/nights/{date})을 그대로 불러,
 * 계획 화면, 계획 알림, 이번 주 화면이 같은 등급을 말하게 한다.
 *
 * 다른 도메인의 Application Service를 부르는 곳은 이곳뿐이다. 평가를 다시 짜면 두 화면과 어긋날 수 있어서 그렇게 했다
 * (docs/decisions.md 2026-12-20 "밤 계획과 피드백").
 */
@Slf4j
@Component
@RequiredArgsConstructor
class PlanEvaluator {

	/** 정책: 다른 곳 대안은 세 곳까지 보여 준다. 출처 없음 */
	static final int ALTERNATIVE_PLACES = 3;

	private final NightRecommendationApplicationService nightRecommendationApplicationService;
	private final NightRecommendationDomainService nightRecommendationDomainService;

	/** 예보를 받지 못하면(또는 장소가 지원 범위를 벗어나면) 평가 없이 돌려준다 */
	PlanEvaluation evaluate(PlanView plan, RecommendationPolicy policy) {
		TravelEstimate travel = travelOf(plan);
		WeekOutlookResponse week;
		try {
			week = nightRecommendationApplicationService.weekAt(new GetWeekOutlookCommand(null, plan.spotId(),
				plan.spotId() == null ? plan.latitude() : null, plan.spotId() == null ? plan.longitude() : null, policy));
		} catch (BaseException e) {
			log.warn("계획 {}의 밤을 평가하지 못했다: {}", plan.id(), e.getErrorCode().getMessage());
			return PlanEvaluation.unavailable(plan.date(), travel, skyOf(plan));
		}
		WeekOutlookResponse.Place place = week.places().get(0);
		boolean closed = isClosed(place, plan.date());
		WeekOutlookResponse.Night night = place.nights().stream()
			.filter(candidate -> candidate.date().equals(plan.date().toString()))
			.findFirst()
			.orElse(null);
		return new PlanEvaluation(plan.date(), night, closed, place.nights(), travel, PlaceSky.of(place));
	}

	/**
	 * 예보 없이 구하는 계획한 곳의 하늘 값. 지난 밤이나 예보를 받지 못한 때에 쓴다. weekAt과 같은 장소와 불빛 조건이라
	 * 값이 같다. 목록에서 뺀 명소처럼 장소를 찾지 못하면 모르는 것으로 둔다.
	 */
	PlaceSky skyOf(PlanView plan) {
		try {
			return nightRecommendationApplicationService.placeSkyAt(plan.spotId(), plan.latitude(), plan.longitude());
		} catch (BaseException e) {
			log.warn("계획 {}의 하늘 값을 구하지 못했다: {}", plan.id(), e.getErrorCode().getMessage());
			return PlaceSky.UNKNOWN;
		}
	}

	/**
	 * 등급이 더 높은 다른 밤과 그 밤의 다른 곳. 계획의 등급이 이미 가장 높으면 둘 다 비어 있다.
	 * 다른 곳은 밤 추천을 그대로 불러 출발지와 내 장소까지 같게 보고, 이 곳보다 등급이 높은 곳만 앞에서 세 곳 고른다.
	 */
	PlanResponse.Alternatives alternatives(PlanView plan, PlanEvaluation evaluation, RecommendationPolicy policy) {
		RecommendationLevel current = evaluation.level() != null ? evaluation.level() : RecommendationLevel.NO;
		if (current == RecommendationLevel.STRONG) {
			return new PlanResponse.Alternatives(List.of(), List.of());
		}
		List<PlanResponse.AlternativeNight> nights = evaluation.betterNights().stream()
			.map(PlanResponse.AlternativeNight::of)
			.toList();
		return new PlanResponse.Alternatives(nights, betterPlaces(plan, current, policy));
	}

	private List<NightRecommendationResponse.Place> betterPlaces(PlanView plan, RecommendationLevel current,
		RecommendationPolicy policy) {
		PlanOrigin origin = plan.origin();
		NightRecommendationResponse recommendation;
		try {
			recommendation = nightRecommendationApplicationService.recommend(new GetNightRecommendationCommand(
				plan.memberId(), plan.date(),
				origin != null ? origin.latitude() : null, origin != null ? origin.longitude() : null,
				policy, null, false));
		} catch (BaseException e) {
			log.warn("계획 {}의 다른 곳을 찾지 못했다: {}", plan.id(), e.getErrorCode().getMessage());
			return List.of();
		}
		PlannedPlace self = plan.planned();
		return recommendation.places().stream()
			.filter(place -> !self.matches(plan.date(), place.spotId(), place.latitude(), place.longitude()))
			.filter(place -> RecommendationLevel.valueOf(place.level()).isAbove(current))
			.limit(ALTERNATIVE_PLACES)
			.toList();
	}

	private TravelEstimate travelOf(PlanView plan) {
		if (plan.origin() == null) {
			return null;
		}
		CandidatePlace place = new CandidatePlace(null, null, plan.spotId(), plan.placeName(), null,
			plan.latitude(), plan.longitude());
		return nightRecommendationDomainService.travelTo(place, plan.origin().latitude(), plan.origin().longitude());
	}

	private static boolean isClosed(WeekOutlookResponse.Place place, LocalDate date) {
		if (place.closedFrom() == null || place.closedUntil() == null) {
			return false;
		}
		return !date.isBefore(LocalDate.parse(place.closedFrom())) && !date.isAfter(LocalDate.parse(place.closedUntil()));
	}
}
