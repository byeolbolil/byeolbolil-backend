package xyz.ncookie.stargazer.domain.plan.entity;

import java.time.Instant;
import java.time.LocalDate;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import xyz.ncookie.stargazer.domain.member.entity.Member;
import xyz.ncookie.stargazer.domain.recommend.model.RecommendationLevel;

/**
 * "이날 밤 이곳에 간다"는 한 사람의 계획(docs/decisions.md 2026-12-20 "밤 계획과 피드백").
 * 한 사람은 한 밤에 계획 하나만 둔다. 취소한 계획은 남기고 상태만 바꾸므로, 같은 밤에 다시 만들 수 있게
 * 유일 제약 대신 PlanDomainService가 막는다.
 *
 * 마지막으로 알려 준 등급과 맑은 시간 시작(lastTold*)이 알림의 기준이다. 예보가 바뀔 때마다 직전 평가가 아니라
 * 이 값과 견주므로, 나빠졌다가 되돌아온 예보는 다시 알리지 않는다.
 */
@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Table(name = "night_plan", indexes = {
	@Index(name = "idx_night_plan_member_night", columnList = "member_id, night_date"),
	@Index(name = "idx_night_plan_night", columnList = "night_date")
})
public class NightPlan {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "member_id", nullable = false)
	private Member member;

	// 그 밤이 시작하는 날짜(NightDates)
	@Column(name = "night_date", nullable = false)
	private LocalDate nightDate;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 10)
	private PlanStatus status;

	// 명소로 정했으면 그 명소의 ID. 좌표로 정했으면 비어 있다
	@Column(name = "spot_id")
	private Long spotId;

	@Column(name = "place_name", nullable = false, length = 100)
	private String placeName;

	@Column(nullable = false)
	private double latitude;

	@Column(nullable = false)
	private double longitude;

	// 이동 시간을 셈하는 출발지. 그 밤 30일 뒤에 지운다
	private Double originLatitude;

	private Double originLongitude;

	@Column(length = 100)
	private String originName;

	@Enumerated(EnumType.STRING)
	@Column(length = 10)
	private RecommendationLevel lastToldLevel;

	private Instant lastToldWindowStart;

	private Instant lastToldAt;

	// 마지막으로 예보가 바뀌었다고 알린 때. 그 뒤 3시간 안의 예고와 확정은 건너뛴다
	private Instant lastChangeSentAt;

	private Instant feedbackAskedAt;

	private Instant feedbackSkippedAt;

	private Instant feedbackGivenAt;

	@Column(nullable = false)
	private Instant createdAt;

	@Column(nullable = false)
	private Instant updatedAt;

	public NightPlan(Member member, LocalDate nightDate, Long spotId, String placeName, double latitude,
		double longitude, Instant now) {
		this.member = member;
		this.nightDate = nightDate;
		this.status = PlanStatus.PLANNED;
		this.spotId = spotId;
		this.placeName = placeName;
		this.latitude = latitude;
		this.longitude = longitude;
		this.createdAt = now;
		this.updatedAt = now;
	}

	public boolean isOwnedBy(Long memberId) {
		return member.getId().equals(memberId);
	}

	public boolean isActive() {
		return status == PlanStatus.PLANNED;
	}

	public boolean hasOrigin() {
		return originLatitude != null && originLongitude != null;
	}

	public void changeDate(LocalDate nightDate, Instant now) {
		this.nightDate = nightDate;
		this.updatedAt = now;
	}

	public void changePlace(Long spotId, String placeName, double latitude, double longitude, Instant now) {
		this.spotId = spotId;
		this.placeName = placeName;
		this.latitude = latitude;
		this.longitude = longitude;
		this.updatedAt = now;
	}

	public void changeOrigin(Double latitude, Double longitude, String name, Instant now) {
		this.originLatitude = latitude;
		this.originLongitude = longitude;
		this.originName = name;
		this.updatedAt = now;
	}

	public void eraseOrigin() {
		this.originLatitude = null;
		this.originLongitude = null;
		this.originName = null;
	}

	public void cancel(Instant now) {
		this.status = PlanStatus.CANCELLED;
		this.updatedAt = now;
	}

	/**
	 * 화면이나 알림으로 이 평가를 알려 줬다. 다음 예보는 이 값과 견준다.
	 *
	 * @param change 예보가 바뀌었다는 알림이었는지
	 */
	public void markTold(RecommendationLevel level, Instant windowStart, Instant now, boolean change) {
		this.lastToldLevel = level;
		this.lastToldWindowStart = windowStart;
		this.lastToldAt = now;
		if (change) {
			this.lastChangeSentAt = now;
		}
	}

	/** 날짜나 장소를 바꾸면 앞서 알린 것은 다른 밤의 이야기라 처음부터 다시 센다 */
	public void resetTold(RecommendationLevel level, Instant windowStart, Instant now) {
		this.lastToldLevel = level;
		this.lastToldWindowStart = windowStart;
		this.lastToldAt = level != null ? now : null;
		this.lastChangeSentAt = null;
	}

	public void markFeedbackAsked(Instant now) {
		this.feedbackAskedAt = now;
	}

	public void skipFeedback(Instant now) {
		if (this.feedbackSkippedAt == null) {
			this.feedbackSkippedAt = now;
		}
	}

	public void markFeedbackGiven(Instant now) {
		this.feedbackGivenAt = now;
	}
}
