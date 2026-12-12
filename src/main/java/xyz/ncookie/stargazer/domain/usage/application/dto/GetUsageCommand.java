package xyz.ncookie.stargazer.domain.usage.application.dto;

import java.time.LocalDate;

import xyz.ncookie.stargazer.domain.usage.dto.request.GetUsageRequest;

public record GetUsageCommand(Long adminId, LocalDate from, LocalDate to) {

	public static GetUsageCommand from(Long adminId, GetUsageRequest request) {
		return new GetUsageCommand(adminId, request.from(), request.to());
	}
}
