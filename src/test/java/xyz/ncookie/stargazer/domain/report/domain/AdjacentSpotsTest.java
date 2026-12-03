package xyz.ncookie.stargazer.domain.report.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import xyz.ncookie.stargazer.domain.report.domain.AdjacentSpots.Candidate;
import xyz.ncookie.stargazer.domain.report.domain.AdjacentSpots.Spot;

/**
 * 명소 바로 옆의 좌표 후기를 어느 명소에 셈하는지. 거리는 ReportLocation의 대권 거리(지구 반지름 6371km)로 잰다.
 * 위도 1도는 그 반지름에서 111,194.9m다.
 */
class AdjacentSpotsTest {

	private static final double METERS_PER_DEGREE = 6_371_000 * Math.PI / 180;
	private static final double LAT = 37.62633;
	private static final double LON = 128.73942;

	private static double north(double meters) {
		return LAT + meters / METERS_PER_DEGREE;
	}

	private static Spot spot(long id, double latitude, double longitude, double[]... points) {
		return new Spot(id, "명소" + id, latitude, longitude, List.of(points));
	}

	private static Candidate shown(double latitude, double longitude) {
		return new Candidate(1L, latitude, longitude, true);
	}

	@Test
	@DisplayName("명소 좌표에서 299m는 그 명소의 후기이고 301m는 아니다")
	void boundary() {
		AdjacentSpots spots = AdjacentSpots.of(List.of(spot(1, LAT, LON)));

		assertThat(spots.spotOf(shown(north(299), LON))).map(Spot::id).contains(1L);
		assertThat(spots.spotOf(shown(north(301), LON))).isEmpty();
	}

	@Test
	@DisplayName("정확히 300m는 든다")
	void exactlyAtRadius() {
		AdjacentSpots spots = AdjacentSpots.of(List.of(spot(1, LAT, LON)));

		assertThat(spots.spotOf(shown(north(299.999), LON))).isPresent();
		assertThat(AdjacentSpots.ADJACENT_METERS).isEqualTo(300);
	}

	@Test
	@DisplayName("명소 좌표에서는 멀어도 서는 자리에서 300m 안이면 그 명소의 후기다")
	void measuresToPoints() {
		// 명소 좌표에서 북쪽 1km에 서는 자리가 있고, 후기는 그 자리에서 북쪽 200m(명소 좌표에서 1.2km)다
		AdjacentSpots spots = AdjacentSpots.of(List.of(spot(1, LAT, LON, new double[] {north(1000), LON})));

		assertThat(spots.spotOf(shown(north(1200), LON))).map(Spot::id).contains(1L);
		assertThat(spots.spotOf(shown(north(1301), LON))).isEmpty();
	}

	@Test
	@DisplayName("두 명소가 다 300m 안이면 더 가까운 명소 하나에만 든다")
	void nearestOfTwoWins() {
		// 1번은 남쪽, 2번은 북쪽 400m. 후기는 1번에서 250m, 2번에서 150m다
		AdjacentSpots spots = AdjacentSpots.of(List.of(spot(1, LAT, LON), spot(2, north(400), LON)));

		assertThat(spots.spotOf(shown(north(250), LON))).map(Spot::id).contains(2L);
		assertThat(spots.spotOf(shown(north(150), LON))).map(Spot::id).contains(1L);
	}

	@Test
	@DisplayName("한 명소의 서는 자리가 다른 명소의 좌표보다 가까우면 서는 자리의 명소다")
	void pointBeatsOtherSpotCoordinate() {
		// 1번의 좌표는 후기에서 200m, 2번의 좌표는 1km 떨어졌지만 2번의 서는 자리는 후기에서 50m다
		AdjacentSpots spots = AdjacentSpots.of(List.of(
			spot(1, north(-200), LON),
			spot(2, north(1000), LON, new double[] {north(50), LON})));

		assertThat(spots.spotOf(shown(LAT, LON))).map(Spot::id).contains(2L);
	}

	@Test
	@DisplayName("거리가 같으면 번호가 작은 명소다")
	void tieGoesToSmallerId() {
		AdjacentSpots spots = AdjacentSpots.of(List.of(spot(7, north(100), LON), spot(3, north(-100), LON)));

		assertThat(spots.spotOf(shown(LAT, LON))).map(Spot::id).contains(3L);
	}

	@Test
	@DisplayName("정확한 자리를 남에게 보이지 않는 후기는 명소 바로 옆이어도 어느 명소에도 들지 않는다")
	void hiddenLocationNeverCounts() {
		AdjacentSpots spots = AdjacentSpots.of(List.of(spot(1, LAT, LON)));

		assertThat(spots.spotOf(new Candidate(1L, north(60), LON, false))).isEmpty();
	}

	@Test
	@DisplayName("명소가 없으면 어디에도 들지 않는다")
	void noSpots() {
		assertThat(AdjacentSpots.of(List.of()).spotOf(shown(LAT, LON))).isEmpty();
	}

	@Test
	@DisplayName("DB에서 좁힐 자리는 고른 명소의 좌표와 서는 자리다")
	void anchorsOfSelectedSpots() {
		AdjacentSpots spots = AdjacentSpots.of(List.of(
			spot(1, LAT, LON, new double[] {north(1000), LON}),
			spot(2, 35.0, 129.0)));

		assertThat(spots.anchorsOf(Set.of(1L))).hasSize(2);
		assertThat(spots.anchorsOf(Set.of(2L))).containsExactly(new double[] {35.0, 129.0});
		assertThat(spots.anchorsOf(Set.of(3L))).isEmpty();
	}

	@Test
	@DisplayName("DB에서 좁히는 사각형은 300m보다 넉넉하다")
	void searchBoxCoversRadius() {
		double latSpanMeters = AdjacentSpots.latitudeSpan() * METERS_PER_DEGREE;
		double lonSpanMeters = AdjacentSpots.longitudeSpan(List.<double[]>of(new double[] {LAT, LON}))
			* METERS_PER_DEGREE * Math.cos(Math.toRadians(LAT));

		assertThat(latSpanMeters).isGreaterThan(300);
		assertThat(lonSpanMeters).isGreaterThan(300);
	}
}
