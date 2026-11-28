package xyz.ncookie.stargazer.support;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

@TestConfiguration(proxyBeanMethods = false)
public class FakeMediaStorageConfig {

	@Bean
	@Primary
	FakeMediaStorage fakeMediaStorage(TestClock clock) {
		return new FakeMediaStorage(clock);
	}
}
