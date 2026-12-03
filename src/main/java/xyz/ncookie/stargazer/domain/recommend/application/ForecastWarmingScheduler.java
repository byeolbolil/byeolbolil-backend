package xyz.ncookie.stargazer.domain.recommend.application;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * 10분마다 새 모델 실행이 나왔는지 보고, 나왔으면 기본 후보 명소의 예보를 미리 받는다.
 * 10분은 모델 실행 시각을 다시 확인하는 주기(WeatherDomainService.MODEL_RUN_CHECK_INTERVAL)에 맞춘 정책값이다.
 * 다른 예약 작업이 도는 정각을 피해 5분부터 센다.
 * forecast-warming.cron을 "-"로 두면 돌지 않는다. 테스트 프로필이 그렇게 둔다.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ForecastWarmingScheduler {

	private final ForecastWarmingApplicationService forecastWarmingApplicationService;

	@Scheduled(cron = "${forecast-warming.cron:0 5/10 * * * *}", zone = "Asia/Seoul")
	public void warm() {
		try {
			forecastWarmingApplicationService.warmDefaultSpots();
		} catch (RuntimeException e) {
			// 미리 받기는 덤이다. 실패해도 사용자 요청은 지금처럼 그때 받는다
			log.warn("예보를 미리 받지 못했습니다.", e);
		}
	}
}
