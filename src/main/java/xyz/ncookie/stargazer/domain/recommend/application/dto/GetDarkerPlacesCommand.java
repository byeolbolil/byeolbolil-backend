package xyz.ncookie.stargazer.domain.recommend.application.dto;

import xyz.ncookie.stargazer.domain.recommend.dto.request.GetDarkerPlacesRequest;

public record GetDarkerPlacesCommand(double latitude, double longitude) {

	public static GetDarkerPlacesCommand from(GetDarkerPlacesRequest request) {
		return new GetDarkerPlacesCommand(request.lat(), request.lon());
	}
}
