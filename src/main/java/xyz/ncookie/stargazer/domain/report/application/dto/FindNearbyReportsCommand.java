package xyz.ncookie.stargazer.domain.report.application.dto;

import xyz.ncookie.stargazer.domain.report.domain.ReportDomainService;
import xyz.ncookie.stargazer.domain.report.dto.request.NearbyReportsRequest;

/** 로그인하지 않았으면 memberId가 null이다 */
public record FindNearbyReportsCommand(
	Long memberId,
	Long spotId,
	Double latitude,
	Double longitude,
	int radiusKm,
	int page
) {

	/** 반경을 빼면 5km, 쪽을 빼면 첫 쪽이다 */
	public static FindNearbyReportsCommand from(Long memberId, NearbyReportsRequest request) {
		return new FindNearbyReportsCommand(memberId, request.spotId(), request.lat(), request.lon(),
			request.radiusKm() != null ? request.radiusKm() : ReportDomainService.DEFAULT_RADIUS_KM,
			request.page() != null ? request.page() : 0);
	}
}
