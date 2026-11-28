package xyz.ncookie.stargazer.domain.media.entity;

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
import jakarta.persistence.UniqueConstraint;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import xyz.ncookie.stargazer.domain.member.entity.Member;

/**
 * 사진이나 영상 하나에 대한 신고. 한 사람이 한 장에 한 번만 한다.
 */
@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Table(name = "observation_report_photo_flag",
	uniqueConstraints = @UniqueConstraint(name = "uk_report_photo_flag_media_member",
		columnNames = {"media_id", "member_id"}))
public class ReportMediaFlag {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "media_id", nullable = false)
	private ReportMedia media;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "member_id", nullable = false)
	private Member member;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 20)
	private FlagReason reason;

	@Column(nullable = false)
	private Instant createdAt;

	public ReportMediaFlag(ReportMedia media, Member member, FlagReason reason, Instant now) {
		this.media = media;
		this.member = member;
		this.reason = reason;
		this.createdAt = now;
	}
}
