package xyz.ncookie.stargazer.domain.recommend.application;

import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.springframework.stereotype.Service;

import lombok.extern.slf4j.Slf4j;
import xyz.ncookie.stargazer.domain.spot.domain.ObservationSpotDomainService;
import xyz.ncookie.stargazer.domain.spot.entity.ObservationSpot;
import xyz.ncookie.stargazer.domain.weather.domain.WeatherDomainService;
import xyz.ncookie.stargazer.domain.weather.model.ForecastCell;
import xyz.ncookie.stargazer.domain.weather.model.ModelRun;

/**
 * 새 모델 실행이 나오면 밤 추천의 기본 후보 명소의 예보를 미리 받아 둔다.
 *
 * 예보는 모델 실행마다 캐시 키가 바뀌므로, 새 실행이 나온 뒤 처음 밤 추천을 연 사람은 명소 120여 곳의 예보를 모두
 * 기다렸다. 그 일을 사람이 오기 전에 해 둔다. 고른 이유와 잰 시간은 docs/decisions.md(2026-12-03)에 있다.
 *
 * 한 곳씩 차례로 받는다. 사용자 요청이 쓰는 병렬 풀과 Open-Meteo 호출 한도를 나눠 쓰지 않게 하려는 것이다.
 * 주 소스가 한 번이라도 실패하면 그 자리에서 멈추고, 다음 확인 때 처음부터 다시 한다. 이미 받은 곳은 캐시에서 바로 넘어간다.
 */
@Slf4j
@Service
public class ForecastWarmingApplicationService {

	private final ObservationSpotDomainService observationSpotDomainService;
	private final WeatherDomainService weatherDomainService;

	/** 마지막으로 끝까지 받아 둔 실행. 서버를 다시 띄우면 비어서 한 번 더 돈다. 캐시에 있는 곳은 외부로 나가지 않는다 */
	private volatile Instant warmedRun;

	public ForecastWarmingApplicationService(
		ObservationSpotDomainService observationSpotDomainService,
		WeatherDomainService weatherDomainService
	) {
		this.observationSpotDomainService = observationSpotDomainService;
		this.weatherDomainService = weatherDomainService;
	}

	/**
	 * 지금 실행의 예보를 아직 받아 두지 않았으면 기본 후보 명소마다 받는다. 같은 칸의 명소는 한 번만 묻는다.
	 * 실행 시각을 모르면(메타 조회가 한 번도 안 된 경우) 받지 않는다. 그때의 캐시는 한 시간짜리라 미리 받을 이유가 적다.
	 *
	 * @return 이번에 확인한 칸의 수. 할 일이 없었으면 0
	 */
	public synchronized int warmDefaultSpots() {
		Optional<ModelRun> run = weatherDomainService.latestModelRun();
		if (run.isEmpty() || run.get().initialisedAt().equals(warmedRun)) {
			return 0;
		}

		List<ObservationSpot> spots = observationSpotDomainService.findRecommendable();
		Set<ForecastCell> cells = new HashSet<>();
		for (ObservationSpot spot : spots) {
			if (spot.getLatitude() == null || spot.getLongitude() == null
				|| !cells.add(ForecastCell.of(spot.getLatitude(), spot.getLongitude()))) {
				continue;
			}
			if (!weatherDomainService.prefetchForecast(spot.getLatitude(), spot.getLongitude())) {
				log.warn("예보를 미리 받다가 주 소스가 실패해 멈춥니다. 다음 확인 때 다시 합니다. run={}, done={}",
					run.get().initialisedAt(), cells.size() - 1);
				return cells.size();
			}
		}

		warmedRun = run.get().initialisedAt();
		log.info("기본 후보 명소의 예보를 미리 받아 두었습니다. run={}, cells={}", warmedRun, cells.size());
		return cells.size();
	}
}
