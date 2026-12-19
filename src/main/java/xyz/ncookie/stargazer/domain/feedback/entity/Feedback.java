package xyz.ncookie.stargazer.domain.feedback.entity;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import xyz.ncookie.stargazer.domain.feedback.model.PlanAnswer;
import xyz.ncookie.stargazer.domain.feedback.model.PlanFeedbackSource;

/**
 * 사용자가 남긴 피드백. 지금은 관리자만 읽지만 나중에 익명으로 공개할 수 있다고 화면에 적는다
 * (docs/decisions.md 2026-12-20 "밤 계획과 피드백").
 *
 * 그래서 회원을 가리키는 열이 없다. 계획에서 온 피드백은 장소, 밤, 그때 앱이 한 평가를 이 줄에 옮겨 적고,
 * 계획 번호(plan_id)는 계획이나 회원이 지워지면 비운다. 외래 키를 두지 않은 것도 그래서다.
 * 고른 답과 글은 따로 둬서, 공개할 때 글만 빼거나 고른 답만 셀 수 있게 한다.
 */
@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Table(name = "feedback", indexes = {
	@Index(name = "idx_feedback_plan", columnList = "plan_id"),
	@Index(name = "idx_feedback_created", columnList = "created_at")
})
public class Feedback {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 10)
	private FeedbackType type;

	// 계획에서 온 피드백의 계획 번호. 계획이나 회원이 지워지면 비운다
	@Column(name = "plan_id")
	private Long planId;

	// 일반 피드백의 갈래
	@Enumerated(EnumType.STRING)
	@Column(length = 10)
	private FeedbackCategory category;

	// 일반 피드백을 남긴 화면의 경로
	@Column(length = 200)
	private String path;

	private Boolean went;

	private Boolean matched;

	// 같지 않았던 점. MismatchReason 이름을 쉼표로 잇는다
	@Column(length = 100)
	private String reasons;

	@Enumerated(EnumType.STRING)
	@Column(name = "missed_reason", length = 10)
	private MissedReason missedReason;

	@Column(length = 1000)
	private String comment;

	// 아래는 계획에서 옮겨 적은 값이다. 일반 피드백에서는 비어 있다
	@Column(name = "place_type", length = 10)
	private String placeType;

	@Column(name = "spot_id")
	private Long spotId;

	@Column(name = "place_name", length = 100)
	private String placeName;

	private Double latitude;

	private Double longitude;

	@Column(name = "night_date")
	private LocalDate nightDate;

	@Column(name = "snapshot_kind", length = 20)
	private String snapshotKind;

	@Column(name = "snapshot_level", length = 10)
	private String snapshotLevel;

	@Column(name = "snapshot_json", columnDefinition = "TEXT")
	private String snapshotJson;

	private Instant snapshotAt;

	@Column(name = "created_at", nullable = false)
	private Instant createdAt;

	public static Feedback ofPlan(PlanFeedbackSource source, PlanAnswer answer, Instant now) {
		Feedback feedback = new Feedback();
		feedback.type = FeedbackType.PLAN;
		feedback.planId = source.planId();
		feedback.went = answer.went();
		feedback.matched = answer.matched();
		feedback.reasons = answer.reasons().isEmpty() ? null
			: answer.reasons().stream().map(Enum::name).collect(Collectors.joining(","));
		feedback.missedReason = answer.missedReason();
		feedback.comment = answer.comment();
		feedback.placeType = source.placeType();
		feedback.spotId = source.spotId();
		feedback.placeName = source.placeName();
		feedback.latitude = source.latitude();
		feedback.longitude = source.longitude();
		feedback.nightDate = source.nightDate();
		feedback.snapshotKind = source.snapshotKind();
		feedback.snapshotLevel = source.snapshotLevel();
		feedback.snapshotJson = source.snapshotJson();
		feedback.snapshotAt = source.snapshotAt();
		feedback.createdAt = now;
		return feedback;
	}

	public static Feedback general(FeedbackCategory category, String comment, String path, Instant now) {
		Feedback feedback = new Feedback();
		feedback.type = FeedbackType.GENERAL;
		feedback.category = category;
		feedback.comment = comment;
		feedback.path = path;
		feedback.createdAt = now;
		return feedback;
	}

	public List<MismatchReason> reasonList() {
		if (reasons == null || reasons.isBlank()) {
			return List.of();
		}
		return Arrays.stream(reasons.split(",")).map(MismatchReason::valueOf).toList();
	}

	public PlanAnswer answer() {
		return new PlanAnswer(Boolean.TRUE.equals(went), matched, reasonList(), missedReason, comment);
	}
}
