package xyz.ncookie.stargazer.domain.feedback.model;

import java.time.Instant;
import java.time.LocalDate;

/**
 * 피드백 줄에 옮겨 적는 계획의 값. 회원을 가리키는 값은 없다. 나중에 익명으로 공개할 수 있게, 계획이나 회원이 지워져도
 * 피드백만으로 어느 곳 어느 밤에 앱이 무엇을 말했는지 읽을 수 있어야 한다.
 *
 * @param placeType    SPOT 또는 POINT
 * @param snapshotKind 마지막으로 적어 둔 평가의 종류. 없으면 null
 * @param snapshotJson 그때의 밤 객체 JSON. 없으면 null
 */
public record PlanFeedbackSource(
	Long planId,
	String placeType,
	Long spotId,
	String placeName,
	double latitude,
	double longitude,
	LocalDate nightDate,
	String snapshotKind,
	String snapshotLevel,
	String snapshotJson,
	Instant snapshotAt
) {
}
