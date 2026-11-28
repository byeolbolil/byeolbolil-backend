package xyz.ncookie.stargazer.domain.alert.entity;

import java.time.Instant;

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
import jakarta.persistence.UniqueConstraint;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import xyz.ncookie.stargazer.domain.member.entity.Member;

/**
 * 한 기기의 푸시 구독. 구독 주소(endpoint)가 기기를 가리키므로 주소마다 한 줄이고, 그 기기에 로그인한 사람의 것이다.
 */
@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Table(name = "push_subscription",
	uniqueConstraints = @UniqueConstraint(name = "uk_push_subscription_endpoint", columnNames = "endpoint"),
	indexes = @Index(name = "idx_push_subscription_member", columnList = "member_id"))
public class PushSubscription {

	/** utf8mb4에서 유니크 인덱스가 3072바이트 안에 들어가는 길이. 주요 푸시 서비스의 주소는 200자 안팎이다 */
	public static final int ENDPOINT_MAX_LENGTH = 700;

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "member_id", nullable = false)
	private Member member;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 20)
	private PushChannel channel;

	@Column(nullable = false, length = ENDPOINT_MAX_LENGTH)
	private String endpoint;

	// 브라우저의 P-256 공개키(65바이트)를 base64url로 적은 것
	@Column(nullable = false, length = 120)
	private String p256dh;

	// 16바이트 auth 비밀을 base64url로 적은 것
	@Column(nullable = false, length = 40)
	private String auth;

	@Column(nullable = false)
	private Instant createdAt;

	@Column(nullable = false)
	private Instant updatedAt;

	public PushSubscription(Member member, String endpoint, String p256dh, String auth, Instant now) {
		this.channel = PushChannel.WEB_PUSH;
		this.endpoint = endpoint;
		this.createdAt = now;
		renew(member, p256dh, auth, now);
	}

	/** 같은 기기가 다시 등록하면 키를 바꾼다. 다른 사람이 그 기기로 로그인해 등록하면 그 사람의 구독이 된다 */
	public void renew(Member member, String p256dh, String auth, Instant now) {
		this.member = member;
		this.p256dh = p256dh;
		this.auth = auth;
		this.updatedAt = now;
	}

	public boolean isOwnedBy(Long memberId) {
		return member.getId().equals(memberId);
	}
}
