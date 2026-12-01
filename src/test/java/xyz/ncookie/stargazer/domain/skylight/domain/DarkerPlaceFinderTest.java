package xyz.ncookie.stargazer.domain.skylight.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import xyz.ncookie.stargazer.domain.skylight.domain.DarkerPlaceFinder.Candidate;
import xyz.ncookie.stargazer.domain.skylight.model.DarkerPlace;
import xyz.ncookie.stargazer.domain.skylight.model.ReachableCell;
import xyz.ncookie.stargazer.domain.skylight.model.SkyLight;

class DarkerPlaceFinderTest {

	// 하늘 밝기(ALR) 9와 그보다 0.1등급 어두운 값. 전체 밝기 1 + ALR이 10에서 10 / 10^0.04로 줄어든다
	private static final double ORIGIN = 9.0;
	private static final double JUST_DISTINCT = 10 / DarkerPlaceFinder.DISTINCT_RATIO - 1;

	@Test
	@DisplayName("0.1등급은 밝기 비로 약 1.096배다")
	void distinctRatio() {
		assertThat(DarkerPlaceFinder.DISTINCT_RATIO).isCloseTo(1.0965, within(1e-4));
	}

	@Test
	@DisplayName("구간마다 가장 어두운 곳을 하나씩, 가까운 구간부터 준다")
	void onePerBand() {
		List<DarkerPlace> places = DarkerPlaceFinder.find(ORIGIN, List.of(
			road(1, 8, 6.0), road(2, 9, 7.5),
			road(3, 20, 4.0), road(4, 24, 5.0),
			road(5, 40, 2.0),
			road(6, 90, 1.0)));

		assertThat(places).extracting(p -> p.cell().network()).containsExactly(1, 3, 5, 6);
		assertThat(places).extracting(DarkerPlace::withinKm).containsExactly(10, 25, 50, 100);
		assertThat(places).extracting(DarkerPlace::distanceKm).containsExactly(8.0, 20.0, 40.0, 90.0);
	}

	@Test
	@DisplayName("기준 좌표보다 0.1등급 넘게 어둡지 않으면 답이 아니다")
	void notDarkerThanOrigin() {
		assertThat(DarkerPlaceFinder.find(ORIGIN, List.of(road(1, 5, JUST_DISTINCT + 0.01)))).isEmpty();
		assertThat(DarkerPlaceFinder.find(ORIGIN, List.of(road(1, 5, ORIGIN + 3)))).isEmpty();
	}

	@Test
	@DisplayName("딱 0.1등급 어두우면 답이다")
	void exactlyDistinct() {
		assertThat(DarkerPlaceFinder.find(ORIGIN, List.of(road(1, 5, JUST_DISTINCT - 1e-9)))).hasSize(1);
	}

	@Test
	@DisplayName("먼 구간에서 가까운 구간의 답보다 뚜렷하게 어두운 곳이 없으면 그 구간은 건너뛴다")
	void skipsBandWithoutImprovement() {
		List<DarkerPlace> places = DarkerPlaceFinder.find(ORIGIN, List.of(
			road(1, 8, 4.0),
			road(2, 20, 3.9),
			road(3, 45, 1.0)));

		assertThat(places).extracting(p -> p.cell().network()).containsExactly(1, 3);
		assertThat(places).extracting(DarkerPlace::withinKm).containsExactly(10, 50);
	}

	@Test
	@DisplayName("구간의 경계 거리는 그 구간에 든다")
	void bandEdge() {
		List<DarkerPlace> places = DarkerPlaceFinder.find(ORIGIN, List.of(road(1, 10.0, 3.0), road(2, 100.01, 0.1)));

		assertThat(places).extracting(DarkerPlace::withinKm).containsExactly(10);
	}

	@Test
	@DisplayName("어둡기가 0.1등급 안으로 같으면 주차장이나 전망대가 있는 곳이 먼저다")
	void amenityFirstAmongEquals() {
		// 전체 밝기 3.0과 3.2는 0.07등급 차이다
		List<DarkerPlace> places = DarkerPlaceFinder.find(ORIGIN, List.of(
			road(1, 3, 2.0),
			cell(2, 9, 2.2, false, true, false),
			road(3, 6, 2.2)));

		assertThat(places).hasSize(1);
		assertThat(places.get(0).cell().network()).isEqualTo(2);
	}

	@Test
	@DisplayName("자리가 따로 없으면 작은 도로가 지나는 곳, 그다음 가까운 곳이 먼저다")
	void smallRoadThenNearest() {
		List<DarkerPlace> places = DarkerPlaceFinder.find(ORIGIN, List.of(
			cell(1, 3, 2.0, false, false, false),
			road(2, 9, 2.2),
			road(3, 6, 2.2)));

		assertThat(places.get(0).cell().network()).isEqualTo(3);
	}

	@Test
	@DisplayName("자리가 있어도 0.1등급 넘게 밝으면 가장 어두운 곳에 밀린다")
	void amenityDoesNotBeatClearlyDarker() {
		List<DarkerPlace> places = DarkerPlaceFinder.find(ORIGIN, List.of(
			road(1, 3, 2.0),
			cell(2, 4, 2.5, false, true, true)));

		assertThat(places.get(0).cell().network()).isEqualTo(1);
	}

	@Test
	@DisplayName("거리 구간은 찾는 범위의 1/10, 1/4, 1/2, 전체이고 반올림한다")
	void bandsFollowRadius() {
		assertThat(DarkerPlaceFinder.bandsKm(100)).containsExactly(10, 25, 50, 100);
		assertThat(DarkerPlaceFinder.bandsKm(30)).containsExactly(3, 8, 15, 30);
		assertThat(DarkerPlaceFinder.bandsKm(200)).containsExactly(20, 50, 100, 200);
		assertThat(DarkerPlaceFinder.bandsKm(DarkerPlaceFinder.MIN_RADIUS_KM)).containsExactly(1, 3, 5, 10);
	}

	@Test
	@DisplayName("범위를 좁히면 범위 밖의 후보는 보지 않고, 마지막 답이 범위 안에서 가장 어두운 곳이다")
	void narrowRadius() {
		List<DarkerPlace> places = DarkerPlaceFinder.find(ORIGIN, List.of(
			road(1, 2.9, 6.0), road(2, 14, 4.0), road(3, 30.0, 3.0), road(4, 30.1, 0.5)), 30);

		assertThat(places).extracting(p -> p.cell().network()).containsExactly(1, 2, 3);
		assertThat(places).extracting(DarkerPlace::withinKm).containsExactly(3, 15, 30);
	}

	@Test
	@DisplayName("범위를 넓히면 100km 너머의 더 어두운 곳까지 닿는다")
	void wideRadius() {
		List<Candidate> candidates = List.of(road(1, 90, 3.0), road(2, 180, 0.5));

		assertThat(DarkerPlaceFinder.find(ORIGIN, candidates)).extracting(p -> p.cell().network()).containsExactly(1);
		assertThat(DarkerPlaceFinder.find(ORIGIN, candidates, 200))
			.extracting(p -> p.cell().network()).containsExactly(1, 2);
	}

	@Test
	@DisplayName("후보가 없으면 비어 있다")
	void noCandidates() {
		assertThat(DarkerPlaceFinder.find(ORIGIN, List.of())).isEmpty();
	}

	// 테스트에서는 도로망 번호를 후보의 이름표로 쓴다
	private static Candidate road(int id, double distanceKm, double skyBrightness) {
		return cell(id, distanceKm, skyBrightness, true, false, false);
	}

	private static Candidate cell(int id, double distanceKm, double skyBrightness, boolean smallRoad, boolean parking,
		boolean viewpoint) {
		return new Candidate(new ReachableCell(37.0, 127.0, id, smallRoad, parking, viewpoint),
			new SkyLight(skyBrightness, 0.5), distanceKm);
	}
}
