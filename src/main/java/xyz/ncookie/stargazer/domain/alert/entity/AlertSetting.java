package xyz.ncookie.stargazer.domain.alert.entity;

import java.time.Instant;
import java.time.LocalTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import xyz.ncookie.stargazer.domain.member.entity.Member;
import xyz.ncookie.stargazer.domain.recommend.model.RecommendationLevel;
import xyz.ncookie.stargazer.domain.recommend.model.RecommendationPolicy;

/**
 * 한 사람의 좋은 밤 알림 설정. 맑은 시간 기준과 선호 시각은 화면 설정의 값을 받아 둔 것이다.
 * 서버가 화면과 같은 기준으로 등급을 매겨야 알림과 화면이 다른 말을 하지 않는다.
 */
@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Table(name = "alert_setting")
public class AlertSetting {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@OneToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "member_id", nullable = false, unique = true)
	private Member member;

	@Column(nullable = false)
	private boolean enabled;

	// 이 등급 이상인 밤만 알린다. GOOD이나 STRONG
	@Enumerated(EnumType.STRING)
	@Column(name = "min_level", nullable = false, length = 10)
	private RecommendationLevel minLevel;

	@Column(name = "min_clear_hours", nullable = false)
	private int minClearHours;

	@Column(name = "prefer_before", nullable = false)
	private LocalTime preferBefore;

	@Column(nullable = false)
	private Instant updatedAt;

	public AlertSetting(Member member, Instant now) {
		this.member = member;
		this.enabled = false;
		this.minLevel = RecommendationLevel.GOOD;
		this.minClearHours = RecommendationPolicy.DEFAULT.minClearHours();
		this.preferBefore = RecommendationPolicy.DEFAULT.preferBefore();
		this.updatedAt = now;
	}

	public void change(boolean enabled, RecommendationLevel minLevel, RecommendationPolicy policy, Instant now) {
		this.enabled = enabled;
		this.minLevel = minLevel;
		this.minClearHours = policy.minClearHours();
		this.preferBefore = policy.preferBefore();
		this.updatedAt = now;
	}

	public RecommendationPolicy policy() {
		return new RecommendationPolicy(minClearHours, preferBefore);
	}
}
