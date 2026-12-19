package xyz.ncookie.stargazer.domain.plan.entity;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import xyz.ncookie.stargazer.domain.recommend.model.RecommendationLevel;

/**
 * 그때 앱이 계획의 밤을 어떻게 말했는지. 밤 객체를 응답과 같은 JSON으로 적어 둔다.
 * 예보는 앞쪽만 주므로 지난 밤의 평가를 다시 만들 수 없어서, 피드백과 견주려면 그때 적어 둬야 한다.
 */
@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Table(name = "night_plan_snapshot")
public class PlanSnapshot {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "plan_id", nullable = false)
	private NightPlan plan;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 20)
	private PlanSnapshotKind kind;

	// 예보를 받지 못했거나 길이 막힌 밤이면 비어 있다
	@Enumerated(EnumType.STRING)
	@Column(length = 10)
	private RecommendationLevel level;

	// /week의 nights[] 항목과 같은 모양의 JSON. 평가가 없으면 비어 있다
	@Column(name = "night_json", columnDefinition = "TEXT")
	private String nightJson;

	@Column(nullable = false)
	private Instant takenAt;

	public PlanSnapshot(NightPlan plan, PlanSnapshotKind kind, RecommendationLevel level, String nightJson,
		Instant takenAt) {
		this.plan = plan;
		this.kind = kind;
		this.level = level;
		this.nightJson = nightJson;
		this.takenAt = takenAt;
	}
}
