package xyz.ncookie.stargazer.domain.alert.entity;

/**
 * 구독이 어느 통로로 알림을 받는지. 지금은 Web Push뿐이고, 네이티브 앱을 만들면 그 푸시를 더한다
 * (docs/decisions.md 2026-11-27 "좋은 밤 알림"의 버린 대안).
 */
public enum PushChannel {
	WEB_PUSH
}
