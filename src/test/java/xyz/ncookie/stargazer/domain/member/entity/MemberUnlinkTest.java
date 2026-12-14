package xyz.ncookie.stargazer.domain.member.entity;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * 연결 해제됨 표시와 다시 로그인했을 때 지우기.
 */
class MemberUnlinkTest {

	private static final Instant UNLINKED = Instant.parse("2026-12-01T00:00:00Z");

	@Test
	@DisplayName("알림이 다시 와도 처음 시각을 그대로 두어 30일이 늘어나지 않는다")
	void repeatedNoticeKeepsFirstTime() {
		Member member = Member.oauth(null, "카카오", AuthProvider.KAKAO, "kakao-1");

		assertThat(member.markUnlinked(UNLINKED)).isTrue();
		assertThat(member.markUnlinked(UNLINKED.plus(Duration.ofDays(10)))).isFalse();

		assertThat(member.getUnlinkedAt()).isEqualTo(UNLINKED);
	}

	@Test
	@DisplayName("다시 로그인하면 표시를 지운다")
	void relink() {
		Member member = Member.oauth(null, "카카오", AuthProvider.KAKAO, "kakao-1");
		member.markUnlinked(UNLINKED);

		assertThat(member.relink()).isTrue();
		assertThat(member.isUnlinked()).isFalse();
		assertThat(member.relink()).isFalse();
	}
}
