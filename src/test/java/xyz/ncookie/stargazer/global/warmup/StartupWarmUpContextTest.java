package xyz.ncookie.stargazer.global.warmup;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationContext;

import xyz.ncookie.stargazer.support.IntegrationTestSupport;

class StartupWarmUpContextTest extends IntegrationTestSupport {

	@Autowired
	private ApplicationContext context;

	@Test
	void 테스트_프로필에서는_미리_불러_두기를_띄우지_않는다() {
		assertThat(context.getBeansOfType(StartupWarmUp.class)).isEmpty();
	}
}
