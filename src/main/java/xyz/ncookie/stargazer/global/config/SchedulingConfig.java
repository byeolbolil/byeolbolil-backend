package xyz.ncookie.stargazer.global.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * 정해진 시각에 도는 작업을 켠다. 지금은 매일 저녁의 밤 평가 기록(NightArchiveScheduler)뿐이다.
 */
@Configuration
@EnableScheduling
public class SchedulingConfig {
}
