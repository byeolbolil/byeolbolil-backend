package xyz.ncookie.stargazer.domain.report.entity;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** 달 단계의 경계. 0·1·5·15·30밤에 바뀐다(정책값) */
class MoonStageTest {

	@Test
	@DisplayName("경계의 아래와 위에서 단계가 바뀐다")
	void boundaries() {
		assertThat(MoonStage.of(0)).isEqualTo(MoonStage.NEW);
		assertThat(MoonStage.of(1)).isEqualTo(MoonStage.CRESCENT);
		assertThat(MoonStage.of(4)).isEqualTo(MoonStage.CRESCENT);
		assertThat(MoonStage.of(5)).isEqualTo(MoonStage.HALF);
		assertThat(MoonStage.of(14)).isEqualTo(MoonStage.HALF);
		assertThat(MoonStage.of(15)).isEqualTo(MoonStage.GIBBOUS);
		assertThat(MoonStage.of(29)).isEqualTo(MoonStage.GIBBOUS);
		assertThat(MoonStage.of(30)).isEqualTo(MoonStage.FULL);
		assertThat(MoonStage.of(1000)).isEqualTo(MoonStage.FULL);
	}

	@Test
	@DisplayName("음수는 빈 달이다")
	void negative() {
		assertThat(MoonStage.of(-3)).isEqualTo(MoonStage.NEW);
	}
}
