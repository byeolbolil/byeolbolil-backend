package xyz.ncookie.stargazer.domain.feedback.entity;

/**
 * 다녀왔는데 앱이 말한 것과 달랐던 점. 구름, 하늘 밝기, 주변의 불빛, 가는 길이나 출입, 그 밖.
 */
public enum MismatchReason {
	CLOUD,
	SKY_BRIGHTNESS,
	NEARBY_LIGHT,
	ACCESS,
	OTHER
}
