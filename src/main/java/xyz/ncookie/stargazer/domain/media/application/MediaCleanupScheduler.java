package xyz.ncookie.stargazer.domain.media.application;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import lombok.RequiredArgsConstructor;

/**
 * 한 시간마다 하루 넘게 완료되지 않은 업로드를 지우고, 업로드 주소가 끝났는데 사진 줄이 없는 열쇠의 파일을 지운다.
 * 지운 사진의 주소로 올라온 파일은 길어야 주소 15분에 한 시간을 더한 만큼 남는다.
 * 매시 20분은 18:00의 밤 평가 기록과 겹치지 않게 고른 값이다.
 * media-cleanup.cron을 "-"로 두면 돌지 않는다. 테스트 프로필이 그렇게 둔다.
 */
@Component
@RequiredArgsConstructor
public class MediaCleanupScheduler {

	private final MediaApplicationService mediaApplicationService;

	@Scheduled(cron = "${media-cleanup.cron:0 20 * * * *}", zone = "Asia/Seoul")
	public void cleanup() {
		mediaApplicationService.cleanupStalePending();
		mediaApplicationService.sweepExpiredGrants();
	}
}
