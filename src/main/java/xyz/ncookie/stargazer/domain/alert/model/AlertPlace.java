package xyz.ncookie.stargazer.domain.alert.model;

import java.time.LocalDate;

import xyz.ncookie.stargazer.domain.recommend.model.ClosedPeriod;
import xyz.ncookie.stargazer.global.web.SitePaths;

/**
 * 알림을 위해 평가하는 저장한 장소 하나.
 *
 * @param spotId 명소를 저장했으면 그 명소의 ID, 직접 고른 자리면 null
 * @param closed 명소의 겨울 통제 기간. 알림은 가라고 권하는 것이라 저장한 명소라도 이 기간의 밤은 뺀다
 */
public record AlertPlace(String name, Long spotId, double latitude, double longitude, ClosedPeriod closed) {

	public boolean isClosedOn(LocalDate date) {
		return closed != null && closed.contains(date);
	}

	/**
	 * 알림을 누르면 여는 프론트의 경로. 명소는 {@code /s/{명소 ID}/{날짜}}, 그 밖의 자리는 {@code /at/{위도},{경도}/{날짜}}다.
	 */
	public String urlFor(LocalDate date) {
		if (spotId != null) {
			return SitePaths.spot(spotId, date);
		}
		return SitePaths.point(latitude, longitude, date);
	}
}
