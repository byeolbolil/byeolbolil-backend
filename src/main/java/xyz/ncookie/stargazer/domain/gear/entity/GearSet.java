package xyz.ncookie.stargazer.domain.gear.entity;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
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

/**
 * 한 사람이 저장해 둔 장비 묶음. "S24 Ultra 맨손", "A7M4 + 14mm f/1.8 + 삼각대" 같은 것이다.
 * 사진을 올릴 때 고르면 그때의 값을 사진에 옮겨 적으므로, 묶음을 고치거나 지워도 올린 사진의 표시는 바뀌지 않는다.
 */
@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Table(name = "gear_set", indexes = @Index(name = "idx_gear_set_member", columnList = "member_id"))
public class GearSet {

	/** 장비 칸 하나의 길이. 남에게 보이고 신고 대상이라 짧게 둔다(docs/decisions.md 2026-11-29 "사진과 영상 후기") */
	public static final int FIELD_MAX = 40;

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "member_id", nullable = false)
	private Member member;

	@Column(nullable = false, length = FIELD_MAX)
	private String name;

	// 폰 기종이나 카메라
	@Column(length = FIELD_MAX)
	private String body;

	@Column(length = FIELD_MAX)
	private String lens;

	// 삼각대, 적도의, 필터 같은 그 밖의 장비
	@Column(length = FIELD_MAX)
	private String extras;

	@Column(nullable = false)
	private Instant createdAt;

	public GearSet(Member member, String name, String body, String lens, String extras, Instant now) {
		this.member = member;
		this.createdAt = now;
		rewrite(name, body, lens, extras);
	}

	public void rewrite(String name, String body, String lens, String extras) {
		this.name = name;
		this.body = body;
		this.lens = lens;
		this.extras = extras;
	}
}
