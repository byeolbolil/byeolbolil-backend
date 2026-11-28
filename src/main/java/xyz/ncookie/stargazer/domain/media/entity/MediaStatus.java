package xyz.ncookie.stargazer.domain.media.entity;

/**
 * 업로드 주소를 내준 뒤 완료 알림까지가 PENDING이다. 완료 알림 때 크기와 형식을 확인하고 READY로 바꾼다.
 * 하루 넘게 PENDING인 것은 지운다.
 */
public enum MediaStatus {

	PENDING,
	READY
}
