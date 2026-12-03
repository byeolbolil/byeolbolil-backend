package xyz.ncookie.stargazer.domain.spot.domain;

import java.util.List;

/**
 * 후기를 받는 명소 하나의 자리. 명소 좌표와, 좌표를 아는 서는 자리(observation_spot_point)들이다.
 * 첫 자리가 차를 대는 곳이고 명소 좌표와 같은 곳인 경우가 많다.
 */
public record ReportablePlace(Long spotId, String title, double latitude, double longitude, List<Position> points) {

	public record Position(double latitude, double longitude) {
	}
}
