package xyz.ncookie.stargazer.domain.alert.application;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import lombok.RequiredArgsConstructor;
import xyz.ncookie.stargazer.domain.alert.model.AlertRun;

/**
 * 좋은 밤 알림을 매일 20:00(예고)과 15:00(확정, 취소)에 돌린다. 시각은 한국 시간이고 근거는 AlertRun에 있다.
 * 서버가 한 대라서 중복 실행을 막는 잠금은 없다. 늘리면 같은 알림이 대수만큼 나간다(docs/decisions.md 2026-11-27).
 * cron을 "-"로 두면 돌지 않는다. 테스트 프로필이 그렇게 둔다.
 */
@Component
@RequiredArgsConstructor
public class NightAlertScheduler {

	private final NightAlertApplicationService nightAlertApplicationService;

	@Scheduled(cron = "${night-alert.preview-cron:0 0 20 * * *}", zone = "Asia/Seoul")
	public void preview() {
		nightAlertApplicationService.run(AlertRun.EVENING);
	}

	@Scheduled(cron = "${night-alert.confirm-cron:0 0 15 * * *}", zone = "Asia/Seoul")
	public void confirm() {
		nightAlertApplicationService.run(AlertRun.AFTERNOON);
	}
}
