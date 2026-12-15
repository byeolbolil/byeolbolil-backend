package xyz.ncookie.stargazer.domain.member.entity;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * 연결 해제됨 표시와 30일 뒤 삭제의 경계.
 */
class MemberUnlinkTest {

	private static final Instant UNLINKED = Instant.parse("2026-12-01T00:00:00Z");

	@Test
	@DisplayName("29일 23시간이 지난 회원은 남기고, 꼭 30일이 지나면 지운다")
	void purgeBoundary() {
		Member member = Member.oauth(null, "카카오", AuthProvider.KAKAO, "kakao-1");
		member.markUnlinked(UNLINKED);

		assertThat(member.isPurgeable(UNLINKED.plus(Duration.ofDays(29).plusHours(23)))).isFalse();
		assertThat(member.isPurgeable(UNLINKED.plus(Duration.ofDays(30)).minusSeconds(1))).isFalse();
		assertThat(member.isPurgeable(UNLINKED.plus(Duration.ofDays(30)))).isTrue();
		assertThat(member.isPurgeable(UNLINKED.plus(Duration.ofDays(45)))).isTrue();
	}

	@Test
	@DisplayName("표시하지 않은 회원은 지우지 않는다")
	void notUnlinked() {
		Member member = Member.oauth(null, "카카오", AuthProvider.KAKAO, "kakao-1");

		assertThat(member.isUnlinked()).isFalse();
		assertThat(member.isPurgeable(UNLINKED.plus(Duration.ofDays(400)))).isFalse();
	}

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
