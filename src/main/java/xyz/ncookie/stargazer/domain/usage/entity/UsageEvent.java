package xyz.ncookie.stargazer.domain.usage.entity;

import java.util.Locale;

import com.fasterxml.jackson.annotation.JsonCreator;

/**
 * 화면 안에서 일어난 일의 이름. 이 목록에 있는 것만 받아서 집계 표에 아무 이름이나 쌓이지 않게 한다.
 */
public enum UsageEvent {

	/** 장소 화면을 열었다 */
	PLACE_OPEN,

	/** 다른 밤을 골랐다 */
	NIGHT_CHANGE,

	/** 길 안내 링크를 눌렀다 */
	DIRECTIONS,

	/** 공유했다 */
	SHARE,

	/** 장소를 저장했다 */
	SAVE,

	/** 알림을 켰다 */
	ALERT_ON,

	/** 별 보기 어려운 밤에 다음 좋은 밤 안내를 눌렀다 */
	NEXT_NIGHT,

	/** 로그인 창을 열었다 */
	LOGIN_OPEN,

	/** 가입을 마쳤다 */
	SIGNUP_DONE;

	/** 대소문자를 가리지 않는다. 목록에 없는 값은 읽을 수 없는 본문으로 400이 된다 */
	@JsonCreator
	public static UsageEvent from(String value) {
		if (value == null) {
			return null;
		}
		return valueOf(value.trim().toUpperCase(Locale.ROOT));
	}
}
