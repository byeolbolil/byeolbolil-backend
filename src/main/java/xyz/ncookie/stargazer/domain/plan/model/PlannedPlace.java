package xyz.ncookie.stargazer.domain.plan.model;

import java.time.LocalDate;

/**
 * 한 사람이 어느 밤에 가기로 한 곳. 좋은 밤 알림이 같은 곳을 두 번 알리지 않게 거를 때 쓴다.
 */
public record PlannedPlace(LocalDate date, Long spotId, double latitude, double longitude) {

	/**
	 * 같은 곳으로 보는 거리. 북마크가 50m 안의 직접 고른 곳을 같은 곳으로 보는 것과 맞춘 정책값이다
	 * (BookmarkDomainService.CUSTOM_DUPLICATE_RADIUS_METERS, docs/decisions.md 2026-11-30).
	 */
	static final double SAME_PLACE_METERS = 50;

	private static final double METERS_PER_DEGREE = 111_320;

	/** 명소가 같거나, 좌표가 50m 안이면 같은 곳이다 */
	public boolean matches(LocalDate night, Long otherSpotId, double otherLatitude, double otherLongitude) {
		if (!date.equals(night)) {
			return false;
		}
		if (spotId != null && spotId.equals(otherSpotId)) {
			return true;
		}
		double dy = (latitude - otherLatitude) * METERS_PER_DEGREE;
		double dx = (longitude - otherLongitude) * METERS_PER_DEGREE * Math.cos(Math.toRadians(latitude));
		return Math.hypot(dx, dy) <= SAME_PLACE_METERS;
	}
}
