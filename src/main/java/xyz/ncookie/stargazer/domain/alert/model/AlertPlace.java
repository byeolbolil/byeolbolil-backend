package xyz.ncookie.stargazer.domain.alert.model;

import java.math.BigDecimal;
import java.time.LocalDate;

import xyz.ncookie.stargazer.domain.recommend.model.ClosedPeriod;

/**
 * 알림을 위해 평가하는 저장한 장소 하나.
 *
 * @param spotId 명소를 저장했으면 그 명소의 ID, 직접 고른 자리면 null
 * @param closed 명소의 겨울 통제 기간. 알림은 가라고 권하는 것이라 저장한 명소라도 이 기간의 밤은 뺀다
 */
public record AlertPlace(String name, Long spotId, double latitude, double longitude, ClosedPeriod closed) {

	/** 주소에 적는 좌표의 자릿수. 프론트의 share-url.ts와 같다(소수 넷째 자리, 약 10m) */
	private static final int COORDINATE_SCALE = 4;

	public boolean isClosedOn(LocalDate date) {
		return closed != null && closed.contains(date);
	}

	/**
	 * 알림을 누르면 여는 프론트의 경로. 명소는 {@code /s/{명소 ID}/{날짜}}, 그 밖의 자리는 {@code /at/{위도},{경도}/{날짜}}다
	 * (docs/decisions.md 2026-11-27 "주소로 여는 장소와 밤, 그리고 공유 카드").
	 */
	public String urlFor(LocalDate date) {
		if (spotId != null) {
			return "/s/" + spotId + "/" + date;
		}
		return "/at/" + coordinate(latitude) + "," + coordinate(longitude) + "/" + date;
	}

	private static String coordinate(double value) {
		return BigDecimal.valueOf(value).setScale(COORDINATE_SCALE, java.math.RoundingMode.HALF_UP)
			.stripTrailingZeros().toPlainString();
	}
}
