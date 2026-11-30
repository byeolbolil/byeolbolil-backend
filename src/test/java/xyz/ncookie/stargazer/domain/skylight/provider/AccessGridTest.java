package xyz.ncookie.stargazer.domain.skylight.provider;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import xyz.ncookie.stargazer.domain.skylight.model.ReachableCell;

/**
 * 클래스패스의 실제 접근 격자를 읽는다. scripts/lightpollution/access_grid.py로 파일을 다시 만들면 수가 조금씩 바뀐다.
 */
class AccessGridTest {

	private static final AccessGrid GRID = new AccessGrid();

	// 뭍과 제주의 도로망 번호. 후보 칸이 많은 순서로 매기므로 뭍이 1, 제주가 2다
	private static final int MAINLAND = 1;
	private static final int JEJU = 2;

	@Test
	@DisplayName("뭍의 도시는 가장 큰 도로망에 속한다")
	void mainlandCities() {
		assertThat(GRID.networkNear(37.5665, 126.978, 5)).hasValue(MAINLAND);   // 서울시청
		assertThat(GRID.networkNear(35.1796, 129.0756, 5)).hasValue(MAINLAND);  // 부산시청
		assertThat(GRID.networkNear(37.62633, 128.73942, 5)).hasValue(MAINLAND); // 안반데기
	}

	@Test
	@DisplayName("다리로 이어진 섬은 뭍과 같은 도로망이다")
	void bridgedIslands() {
		assertThat(GRID.networkNear(34.88, 128.62, 5)).hasValue(MAINLAND);  // 거제도
		assertThat(GRID.networkNear(37.75, 126.49, 5)).hasValue(MAINLAND);  // 강화도
	}

	@Test
	@DisplayName("제주는 뭍과 다른 도로망이다")
	void jeju() {
		assertThat(GRID.networkNear(33.4996, 126.5312, 5)).hasValue(JEJU);
	}

	@Test
	@DisplayName("배로만 닿는 섬은 뭍도 제주도 아닌 도로망이다")
	void ferryIsland() {
		int ulleung = GRID.networkNear(37.4844, 130.9057, 5).orElseThrow();  // 울릉도 도동

		assertThat(ulleung).isNotIn(MAINLAND, JEJU);
	}

	@Test
	@DisplayName("둘레에 길이 없으면 도로망이 없다")
	void noRoadNearby() {
		assertThat(GRID.networkNear(37.0, 130.3, 5)).isEmpty();   // 동해 한가운데
		assertThat(GRID.networkNear(35.0, 140.0, 5)).isEmpty();   // 격자 밖
	}

	@Test
	@DisplayName("둘레의 칸은 바란 도로망의 것만, 네모 안에서만 준다")
	void cellsAround() {
		// 제주시청에서 100km. 네모 안에 남해안의 섬과 뭍의 남쪽 끝이 든다
		List<ReachableCell> jeju = GRID.cellsAround(33.4996, 126.5312, 100, JEJU);
		List<ReachableCell> mainland = GRID.cellsAround(33.4996, 126.5312, 100, MAINLAND);

		assertThat(jeju).hasSizeGreaterThan(1500).allSatisfy(cell -> {
			assertThat(cell.network()).isEqualTo(JEJU);
			assertThat(cell.latitude()).isBetween(33.1, 33.6);
			assertThat(cell.longitude()).isBetween(126.1, 127.0);
		});
		assertThat(mainland).isNotEmpty().allSatisfy(cell -> assertThat(cell.latitude()).isGreaterThan(34.0));
	}

	@Test
	@DisplayName("주차장이 있는 칸과 없는 칸, 큰 도로만 지나는 칸이 모두 있다")
	void flags() {
		List<ReachableCell> cells = GRID.cellsAround(37.5665, 126.978, 50, MAINLAND);

		assertThat(cells).anyMatch(ReachableCell::parking).anyMatch(cell -> !cell.parking());
		assertThat(cells).anyMatch(ReachableCell::viewpoint);
		assertThat(cells).anyMatch(ReachableCell::smallRoad).anyMatch(cell -> !cell.smallRoad() && !cell.hasAmenity());
	}
}
