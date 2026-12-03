package xyz.ncookie.stargazer.domain.recommend.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import xyz.ncookie.stargazer.domain.spot.domain.ObservationSpotDomainService;
import xyz.ncookie.stargazer.domain.spot.entity.ObservationSpot;
import xyz.ncookie.stargazer.domain.weather.domain.WeatherDomainService;
import xyz.ncookie.stargazer.domain.weather.model.ModelRun;

/**
 * 새 모델 실행이 나왔을 때만, 칸마다 한 번씩, 주 소스가 되는 동안만 예보를 미리 받는지 확인한다. 협력 객체는 모두 대역이다.
 */
class ForecastWarmingApplicationServiceTest {

	private static final ModelRun RUN = new ModelRun(Instant.parse("2026-12-03T00:00:00Z"), Duration.ofHours(6));
	private static final ModelRun NEXT_RUN = new ModelRun(Instant.parse("2026-12-03T06:00:00Z"), Duration.ofHours(6));

	private ObservationSpotDomainService observationSpotDomainService;
	private WeatherDomainService weatherDomainService;
	private ForecastWarmingApplicationService service;

	@BeforeEach
	void setUp() {
		observationSpotDomainService = mock(ObservationSpotDomainService.class);
		weatherDomainService = mock(WeatherDomainService.class);
		service = new ForecastWarmingApplicationService(observationSpotDomainService, weatherDomainService);

		when(weatherDomainService.latestModelRun()).thenReturn(Optional.of(RUN));
		when(weatherDomainService.prefetchForecast(anyDouble(), anyDouble())).thenReturn(true);
	}

	@Test
	@DisplayName("새 실행이면 명소마다 예보를 받는다")
	void warmsEverySpot() {
		spots(spot(37.6254, 128.9392), spot(36.0000, 127.5000));

		assertThat(service.warmDefaultSpots()).isEqualTo(2);

		verify(weatherDomainService).prefetchForecast(37.6254, 128.9392);
		verify(weatherDomainService).prefetchForecast(36.0000, 127.5000);
	}

	@Test
	@DisplayName("같은 칸의 명소는 한 번만 묻고, 칸 경계를 넘으면 따로 묻는다")
	void oneCallPerCell() {
		// 0.05° 칸의 경계는 x.x25와 x.x75다. 36.024와 36.001은 같은 칸(720), 36.026은 다음 칸(721)이다
		spots(spot(36.001, 127.5), spot(36.024, 127.5), spot(36.026, 127.5));

		assertThat(service.warmDefaultSpots()).isEqualTo(2);

		verify(weatherDomainService).prefetchForecast(36.001, 127.5);
		verify(weatherDomainService, never()).prefetchForecast(36.024, 127.5);
		verify(weatherDomainService).prefetchForecast(36.026, 127.5);
	}

	@Test
	@DisplayName("같은 실행을 이미 받아 두었으면 명소를 읽지도 않는다")
	void sameRunIsSkipped() {
		spots(spot(37.6254, 128.9392));
		service.warmDefaultSpots();

		assertThat(service.warmDefaultSpots()).isZero();

		verify(observationSpotDomainService, times(1)).findRecommendable();
		verify(weatherDomainService, times(1)).prefetchForecast(anyDouble(), anyDouble());
	}

	@Test
	@DisplayName("다음 실행이 나오면 다시 받는다")
	void nextRunIsWarmed() {
		spots(spot(37.6254, 128.9392));
		service.warmDefaultSpots();

		when(weatherDomainService.latestModelRun()).thenReturn(Optional.of(NEXT_RUN));
		assertThat(service.warmDefaultSpots()).isEqualTo(1);

		verify(weatherDomainService, times(2)).prefetchForecast(37.6254, 128.9392);
	}

	@Test
	@DisplayName("실행 시각을 모르면 받지 않는다")
	void unknownRun() {
		when(weatherDomainService.latestModelRun()).thenReturn(Optional.empty());

		assertThat(service.warmDefaultSpots()).isZero();

		verifyNoInteractions(observationSpotDomainService);
		verify(weatherDomainService, never()).prefetchForecast(anyDouble(), anyDouble());
	}

	@Test
	@DisplayName("주 소스가 실패하면 남은 명소는 묻지 않고 멈추고, 다음 확인 때 같은 실행을 처음부터 다시 한다")
	void stopsOnFailureAndRetries() {
		spots(spot(37.6254, 128.9392), spot(36.0000, 127.5000), spot(35.0000, 126.5000));
		when(weatherDomainService.prefetchForecast(36.0000, 127.5000)).thenReturn(false);

		assertThat(service.warmDefaultSpots()).isEqualTo(2);
		verify(weatherDomainService, never()).prefetchForecast(35.0000, 126.5000);

		when(weatherDomainService.prefetchForecast(36.0000, 127.5000)).thenReturn(true);
		assertThat(service.warmDefaultSpots()).isEqualTo(3);
		verify(weatherDomainService).prefetchForecast(35.0000, 126.5000);
	}

	@Test
	@DisplayName("좌표가 없는 명소는 건너뛴다")
	void spotWithoutCoordinates() {
		spots(spot(null, null), spot(36.0000, 127.5000));

		assertThat(service.warmDefaultSpots()).isEqualTo(1);
	}

	private void spots(ObservationSpot... spots) {
		when(observationSpotDomainService.findRecommendable()).thenReturn(List.of(spots));
	}

	private static ObservationSpot spot(Double latitude, Double longitude) {
		ObservationSpot spot = mock(ObservationSpot.class);
		when(spot.getLatitude()).thenReturn(latitude);
		when(spot.getLongitude()).thenReturn(longitude);
		return spot;
	}
}
