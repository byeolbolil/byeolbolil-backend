package xyz.ncookie.stargazer.global.time;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;

/**
 * 밤을 그 밤이 시작하는 날짜로 부른다. 밤 추천, 관측 후기, 밤 평가 기록이 같은 날짜를 쓰도록 한곳에 둔다.
 */
public final class NightDates {

	// 지금은 국내 장소만 다루므로 날짜와 시각을 모두 한국 시간으로 읽는다.
	public static final ZoneId ZONE = ZoneId.of("Asia/Seoul");

	// 정책: 새벽 4시 전에는 아직 지난 저녁에 시작한 밤을 "오늘 밤"으로 본다. 그 뒤로는 다가오는 밤이다.
	public static final int NIGHT_ROLLOVER_HOUR = 4;

	private NightDates() {
	}

	/** 지금 시각의 "오늘 밤"이 시작하는 날짜 */
	public static LocalDate tonight(Clock clock) {
		return tonight(clock.instant());
	}

	/** 그 시각의 "오늘 밤"이 시작하는 날짜 */
	public static LocalDate tonight(Instant instant) {
		ZonedDateTime now = instant.atZone(ZONE);
		return (now.getHour() < NIGHT_ROLLOVER_HOUR) ? now.toLocalDate().minusDays(1) : now.toLocalDate();
	}
}
