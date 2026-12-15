package xyz.ncookie.stargazer.domain.member.application;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import lombok.RequiredArgsConstructor;

/**
 * 매일 04:40에 제공자에서 연결을 끊은 지 30일이 지난 회원을 지운다. 사용자가 거의 없는 새벽이고,
 * 다른 정해진 작업(매시 20분의 업로드 정리, 매시 5분부터 10분마다의 예보 미리 받기)과 겹치지 않게 고른 시각이다.
 * member-purge.cron을 "-"로 두면 돌지 않는다. 테스트 프로필이 그렇게 둔다.
 */
@Component
@RequiredArgsConstructor
public class UnlinkedMemberPurgeScheduler {

	private final MemberApplicationService memberApplicationService;

	@Scheduled(cron = "${member-purge.cron:0 40 4 * * *}", zone = "Asia/Seoul")
	public void purge() {
		memberApplicationService.purgeUnlinked();
	}
}
