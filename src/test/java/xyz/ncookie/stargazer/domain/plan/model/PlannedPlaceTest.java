package xyz.ncookie.stargazer.domain.plan.model;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class PlannedPlaceTest {

	private static final LocalDate NIGHT = LocalDate.of(2026, 12, 24);
	/** 위도 1도는 약 111.32km라, 0.0004도는 약 44.5m, 0.0005도는 약 55.7m다 */
	private static final PlannedPlace POINT = new PlannedPlace(NIGHT, null, 37.6300, 128.7400);

	@Test
	@DisplayName("같은 명소면 좌표와 상관없이 같은 곳이다")
	void sameSpot() {
		assertThat(new PlannedPlace(NIGHT, 1L, 37.0, 128.0).matches(NIGHT, 1L, 36.0, 127.0)).isTrue();
	}

	@Test
	@DisplayName("50m 안은 같은 곳, 넘으면 다른 곳이다")
	void fiftyMeters() {
		assertThat(POINT.matches(NIGHT, null, 37.6304, 128.7400)).isTrue();
		assertThat(POINT.matches(NIGHT, null, 37.6305, 128.7400)).isFalse();
	}

	@Test
	@DisplayName("다른 밤이면 같은 곳이어도 맞지 않는다")
	void otherNight() {
		assertThat(POINT.matches(NIGHT.plusDays(1), null, 37.6300, 128.7400)).isFalse();
	}
}
