package xyz.ncookie.stargazer.domain.alert.model;

import java.time.LocalDate;

/**
 * 하루 두 번의 알림 실행. 시각은 한국 시간이고 정책값이다(docs/decisions.md 2026-11-27 "좋은 밤 알림").
 * 20:00은 다음 날 일정을 정하는 저녁이고, 15:00은 두 시간 거리의 명소로 해 지기 전에 떠날 수 있는 때다.
 */
public enum AlertRun {

	/**
	 * 20:00. 내일 밤과 모레 밤을 보고 예고한다. 모레보다 먼 구름 예보는 자주 뒤집혀서 더 멀리 보지 않는다
	 * (docs/SCORING.md "구름", Ye & Chen 2013).
	 */
	EVENING(1, 2),
	/** 15:00. 오늘 밤을 보고 확정하거나 취소한다 */
	AFTERNOON(0, 1);

	private final int firstNightOffset;
	private final int nights;

	AlertRun(int firstNightOffset, int nights) {
		this.firstNightOffset = firstNightOffset;
		this.nights = nights;
	}

	public LocalDate firstNight(LocalDate tonight) {
		return tonight.plusDays(firstNightOffset);
	}

	public int nights() {
		return nights;
	}
}
