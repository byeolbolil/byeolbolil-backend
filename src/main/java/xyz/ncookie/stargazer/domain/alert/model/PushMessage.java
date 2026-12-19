package xyz.ncookie.stargazer.domain.alert.model;

import java.time.Duration;
import java.time.LocalDate;

/**
 * 좋은 밤 알림 밖의 푸시 한 건(밤 계획 알림 등). 본문 모양은 좋은 밤 알림과 같다.
 *
 * @param kind   서비스 워커가 읽는 종류 이름
 * @param ttl    기기가 꺼져 있을 때 푸시 서비스가 기다리는 시간
 * @param urgent 높은 긴급도로 보낼지
 */
public record PushMessage(
	String kind,
	LocalDate date,
	String title,
	String body,
	String url,
	String tag,
	Duration ttl,
	boolean urgent
) {
}
