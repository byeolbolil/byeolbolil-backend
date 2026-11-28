package xyz.ncookie.stargazer.domain.alert.model;

import java.time.LocalDate;

import xyz.ncookie.stargazer.domain.alert.entity.NightAlertKind;

/** 이미 보낸 알림. 취소 알림은 예고의 장소와 주소를 다시 쓴다 */
public record SentAlert(LocalDate date, NightAlertKind kind, String placeName, String url) {
}
