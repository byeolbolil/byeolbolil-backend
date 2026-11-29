package xyz.ncookie.stargazer.domain.report.entity;

import java.time.Instant;
import java.time.LocalDate;
import java.util.EnumSet;
import java.util.Set;

import jakarta.persistence.Column;
import jakarta.persistence.Convert;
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
import jakarta.persistence.UniqueConstraint;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import xyz.ncookie.stargazer.domain.member.entity.Member;
import xyz.ncookie.stargazer.domain.spot.entity.ObservationSpot;

/**
 * 한 사람이 한 명소에 다녀온 하룻밤의 후기. 한 사람이 한 명소의 한 밤에 하나만 남긴다.
 * 다시 남기면 같은 줄을 고쳐 쓰므로 id가 그대로다. 나중에 사진을 붙이면 이 id를 가리킨다.
 */
@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Table(name = "observation_report",
	uniqueConstraints = @UniqueConstraint(
		name = "uk_observation_report_member_spot_night", columnNames = {"member_id", "spot_id", "night_date"}),
	indexes = {
		@Index(name = "idx_observation_report_spot_night", columnList = "spot_id, night_date"),
		// 회원별 다녀온 밤을 세고 프로필의 후기를 늦은 밤부터 읽는다
		@Index(name = "idx_observation_report_member_night", columnList = "member_id, night_date")
	})
public class ObservationReport {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "member_id", nullable = false)
	private Member member;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "spot_id", nullable = false)
	private ObservationSpot spot;

	// 그 밤이 시작한 날짜. 밤 추천과 night_archive와 같은 기준이다(NightDates)
	@Column(name = "night_date", nullable = false)
	private LocalDate nightDate;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 20)
	private ReportOutcome outcome;

	@Convert(converter = ReportConditionsConverter.class)
	@Column(nullable = false, length = 100)
	private Set<ReportCondition> conditions = EnumSet.noneOf(ReportCondition.class);

	// 사진을 붙인 후기에 함께 적는 글. 사진이 보이지 않으면 남에게도 보이지 않는다
	// (docs/decisions.md 2026-11-29 "사진과 영상 후기")
	@Column(length = TEXT_MAX)
	private String text;

	@Column(nullable = false)
	private Instant createdAt;

	@Column(nullable = false)
	private Instant updatedAt;

	/** 글의 길이. 이슈 #39에서 정한 정책값이다 */
	public static final int TEXT_MAX = 2000;

	public ObservationReport(Member member, ObservationSpot spot, LocalDate nightDate,
		ReportOutcome outcome, Set<ReportCondition> conditions, String text, Instant now) {
		this.member = member;
		this.spot = spot;
		this.nightDate = nightDate;
		this.createdAt = now;
		rewrite(outcome, conditions, text, now);
	}

	/** 같은 밤의 후기를 다시 남기면 고른 것과 글을 바꾼다. 붙은 사진은 그대로다 */
	public void rewrite(ReportOutcome outcome, Set<ReportCondition> conditions, String text, Instant now) {
		this.outcome = outcome;
		this.text = text;
		this.conditions = (conditions == null || conditions.isEmpty())
			? EnumSet.noneOf(ReportCondition.class)
			: EnumSet.copyOf(conditions);
		this.updatedAt = now;
	}
}
