package xyz.ncookie.stargazer.domain.plan.application.dto;

import java.time.LocalDate;

import xyz.ncookie.stargazer.domain.plan.dto.request.UpdatePlanRequest;
import xyz.ncookie.stargazer.domain.plan.model.PlanOrigin;

/**
 * 빠진 값(null)은 그대로 둔다.
 */
public record UpdatePlanCommand(
	Long memberId,
	Long planId,
	LocalDate date,
	Long spotId,
	Double latitude,
	Double longitude,
	String name,
	PlanOrigin origin
) {

	public static UpdatePlanCommand from(Long memberId, Long planId, UpdatePlanRequest request) {
		return new UpdatePlanCommand(memberId, planId, request.date(), request.spotId(), request.latitude(),
			request.longitude(), request.name(), request.origin() != null ? request.origin().toOrigin() : null);
	}

	public boolean changesPlace() {
		return spotId != null || latitude != null || longitude != null || name != null;
	}
}
