package xyz.ncookie.stargazer.domain.recommend.application;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import lombok.RequiredArgsConstructor;

/**
 * 매일 18:00에 오늘 밤의 평가를 적는다.
 * 18:00은 겨울에도 해가 지기 전이라는 것 말고 근거가 없는 정책값이다(docs/decisions.md 2026-11-27 "관측 후기").
 * night-archive.cron을 "-"로 두면 돌지 않는다. 테스트 프로필이 그렇게 둔다.
 */
@Component
@RequiredArgsConstructor
public class NightArchiveScheduler {

	private final NightArchiveApplicationService nightArchiveApplicationService;

	@Scheduled(cron = "${night-archive.cron:0 0 18 * * *}", zone = "Asia/Seoul")
	public void archiveTonight() {
		nightArchiveApplicationService.archiveTonight();
	}
}
