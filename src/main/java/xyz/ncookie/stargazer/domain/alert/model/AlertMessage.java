package xyz.ncookie.stargazer.domain.alert.model;

import java.time.LocalDate;

import xyz.ncookie.stargazer.domain.alert.entity.NightAlertKind;

/**
 * 한 사람에게 보낼 알림 한 건.
 *
 * @param kind       종류. 켤 때의 확인 알림은 null이다
 * @param date       알리는 밤. 확인 알림은 null이다
 * @param placeName  맨 앞에 적은 장소
 * @param placeCount 기준 등급 이상인 장소의 수. 취소와 확인 알림은 0이다
 * @param url        누르면 여는 프론트의 경로
 */
public record AlertMessage(
	NightAlertKind kind,
	LocalDate date,
	String title,
	String body,
	String url,
	String placeName,
	int placeCount
) {

	/** 기기에서 같은 밤의 알림이 앞의 것을 대신하게 하는 꼬리표. 예고 뒤의 확정이나 취소가 예고를 덮는다 */
	public String tag() {
		return date != null ? "night-" + date : "alert-enabled";
	}
}
