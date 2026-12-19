package xyz.ncookie.stargazer.domain.plan.application;

import java.time.Instant;
import java.time.LocalDate;

import xyz.ncookie.stargazer.domain.plan.entity.NightPlan;
import xyz.ncookie.stargazer.domain.plan.model.PlanOrigin;
import xyz.ncookie.stargazer.domain.plan.model.PlanWatch;
import xyz.ncookie.stargazer.domain.plan.model.PlannedPlace;
import xyz.ncookie.stargazer.domain.recommend.model.RecommendationLevel;

/**
 * 트랜잭션 밖에서 예보를 받는 동안 들고 있으려고 엔티티에서 옮겨 둔 계획의 값.
 */
record PlanView(
	Long id,
	Long memberId,
	LocalDate date,
	Long spotId,
	String placeName,
	double latitude,
	double longitude,
	PlanOrigin origin,
	RecommendationLevel lastToldLevel,
	Instant lastToldWindowStart,
	Instant lastToldAt,
	Instant lastChangeSentAt,
	Instant feedbackAskedAt,
	Instant feedbackSkippedAt,
	Instant feedbackGivenAt
) {

	static PlanView of(NightPlan plan) {
		PlanOrigin origin = plan.hasOrigin()
			? new PlanOrigin(plan.getOriginLatitude(), plan.getOriginLongitude(), plan.getOriginName())
			: null;
		return new PlanView(plan.getId(), plan.getMember().getId(), plan.getNightDate(), plan.getSpotId(),
			plan.getPlaceName(), plan.getLatitude(), plan.getLongitude(), origin, plan.getLastToldLevel(),
			plan.getLastToldWindowStart(), plan.getLastToldAt(), plan.getLastChangeSentAt(), plan.getFeedbackAskedAt(),
			plan.getFeedbackSkippedAt(), plan.getFeedbackGivenAt());
	}

	PlanWatch watch() {
		return new PlanWatch(id, date, placeName, lastToldLevel, lastToldWindowStart, lastChangeSentAt);
	}

	PlannedPlace planned() {
		return new PlannedPlace(date, spotId, latitude, longitude);
	}

	boolean isFeedbackDue() {
		return feedbackGivenAt == null && feedbackSkippedAt == null;
	}
}
