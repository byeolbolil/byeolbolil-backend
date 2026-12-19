package xyz.ncookie.stargazer.domain.plan.application.dto;

import java.time.LocalDate;

import xyz.ncookie.stargazer.domain.plan.dto.request.CreatePlanRequest;
import xyz.ncookie.stargazer.domain.plan.model.PlanOrigin;

/**
 * @param origin 출발지. 없으면 null
 */
public record CreatePlanCommand(
	Long memberId,
	LocalDate date,
	Long spotId,
	Double latitude,
	Double longitude,
	String name,
	PlanOrigin origin
) {

	public static CreatePlanCommand from(Long memberId, CreatePlanRequest request) {
		return new CreatePlanCommand(memberId, request.date(), request.spotId(), request.latitude(),
			request.longitude(), request.name(), request.origin() != null ? request.origin().toOrigin() : null);
	}
}
