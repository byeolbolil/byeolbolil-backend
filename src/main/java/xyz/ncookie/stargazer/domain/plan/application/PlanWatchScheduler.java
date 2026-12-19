package xyz.ncookie.stargazer.domain.plan.application;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import xyz.ncookie.stargazer.domain.plan.model.PlanTrigger;

/**
 * 계획 알림의 일정. 시각은 모두 한국 시간이다(docs/decisions.md 2026-12-20 "밤 계획과 피드백").
 *
 * - 10분마다 새 모델 실행이 나왔는지 보고, 나왔으면 다가오는 계획을 다시 평가한다. 예보 미리 받기(5분부터)가 받아 둔 뒤에
 *   돌도록 7분부터 센다.
 * - 08:00 밤사이 미뤄 둔 바뀜, 15:00 당일 확정, 20:00 전날 예고, 12:00 어젯밤 피드백 요청, 04:50 지난 출발지 지우기.
 * cron을 "-"로 두면 돌지 않는다. 테스트 프로필이 모두 그렇게 둔다. 서버가 한 대라 중복 실행을 막는 잠금은 없다.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class PlanWatchScheduler {

	private final PlanWatchApplicationService planWatchApplicationService;

	@Scheduled(cron = "${plan-watch.forecast-cron:0 7/10 * * * *}", zone = "Asia/Seoul")
	public void forecast() {
		try {
			planWatchApplicationService.checkForecast();
		} catch (RuntimeException e) {
			log.warn("계획을 다시 평가하지 못했습니다.", e);
		}
	}

	@Scheduled(cron = "${plan-watch.morning-cron:0 0 8 * * *}", zone = "Asia/Seoul")
	public void morning() {
		planWatchApplicationService.watch(PlanTrigger.MORNING);
	}

	@Scheduled(cron = "${plan-watch.confirm-cron:0 0 15 * * *}", zone = "Asia/Seoul")
	public void confirm() {
		planWatchApplicationService.watch(PlanTrigger.CONFIRM);
	}

	@Scheduled(cron = "${plan-watch.preview-cron:0 0 20 * * *}", zone = "Asia/Seoul")
	public void preview() {
		planWatchApplicationService.watch(PlanTrigger.PREVIEW);
	}

	@Scheduled(cron = "${plan-watch.feedback-cron:0 0 12 * * *}", zone = "Asia/Seoul")
	public void feedback() {
		planWatchApplicationService.askFeedback();
	}

	@Scheduled(cron = "${plan-watch.cleanup-cron:0 50 4 * * *}", zone = "Asia/Seoul")
	public void cleanup() {
		planWatchApplicationService.eraseOldOrigins();
	}
}
