package xyz.ncookie.stargazer.global.web;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;

/**
 * 웹 화면에서 한 장소와 한 밤을 여는 경로. 명소는 {@code /s/{명소 ID}[/{날짜}]}, 그 밖의 자리는
 * {@code /at/{위도},{경도}[/{날짜}]}다(docs/decisions.md 2026-11-27 "주소로 여는 장소와 밤, 그리고 공유 카드").
 * 좋은 밤 알림과 MCP 도구가 같은 경로를 쓴다.
 */
public final class SitePaths {

	/** 주소에 적는 좌표의 자릿수. 프론트의 share-url.ts와 같다(소수 넷째 자리, 약 10m) */
	private static final int COORDINATE_SCALE = 4;

	private SitePaths() {
	}

	/** @param date 밤을 고르지 않고 명소만 열 때는 null */
	public static String spot(long spotId, LocalDate date) {
		return "/s/" + spotId + (date != null ? "/" + date : "");
	}

	/** @param date 밤을 고르지 않고 자리만 열 때는 null */
	public static String point(double latitude, double longitude, LocalDate date) {
		return "/at/" + coordinate(latitude) + "," + coordinate(longitude) + (date != null ? "/" + date : "");
	}

	/** 소수 넷째 자리에서 반올림하고 끝의 0을 뗀다. 128.5100은 128.51이 된다 */
	static String coordinate(double value) {
		return BigDecimal.valueOf(value).setScale(COORDINATE_SCALE, RoundingMode.HALF_UP)
			.stripTrailingZeros().toPlainString();
	}
}
