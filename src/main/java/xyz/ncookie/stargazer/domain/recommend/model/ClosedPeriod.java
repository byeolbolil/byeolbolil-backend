package xyz.ncookie.stargazer.domain.recommend.model;

import java.time.LocalDate;

/**
 * 길이 막히거나 주차장을 닫아서 갈 수 없는 기간. 겨울에 통제되는 고갯길과 고원이 해당한다.
 *
 * @param from        막히는 첫날
 * @param until       막히는 마지막 날
 * @param noticeTitle 올겨울 통제를 알린 공지(지자체 발표, 국립공원공단 통제 안내)의 제목. 공지를 찾지 못해 예년 날짜로
 *                    잡은 기간이면 null
 * @param noticeUrl   그 공지의 주소. 제목과 함께 있거나 함께 없다
 */
public record ClosedPeriod(LocalDate from, LocalDate until, String noticeTitle, String noticeUrl) {

	public ClosedPeriod(LocalDate from, LocalDate until) {
		this(from, until, null, null);
	}

	/** 그 날짜에 시작하는 밤에 갈 수 없는지 */
	public boolean contains(LocalDate date) {
		return !date.isBefore(from) && !date.isAfter(until);
	}

	/** 올겨울 통제를 알린 공지가 있는지. 없으면 예년 날짜로 잡은 기간이다 */
	public boolean hasNotice() {
		return noticeUrl != null;
	}
}
