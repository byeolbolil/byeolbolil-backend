package xyz.ncookie.stargazer.domain.recommend.application.dto;

import xyz.ncookie.stargazer.domain.recommend.dto.request.GetDarkerPlacesRequest;
import xyz.ncookie.stargazer.domain.skylight.domain.DarkerPlaceFinder;

public record GetDarkerPlacesCommand(double latitude, double longitude, int radiusKm) {

	public static GetDarkerPlacesCommand from(GetDarkerPlacesRequest request) {
		int radiusKm = request.radiusKm() != null ? request.radiusKm() : DarkerPlaceFinder.DEFAULT_RADIUS_KM;
		return new GetDarkerPlacesCommand(request.lat(), request.lon(), radiusKm);
	}
}
