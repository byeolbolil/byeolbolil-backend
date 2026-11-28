package xyz.ncookie.stargazer.domain.media.entity;

import java.time.Instant;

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

/**
 * 내준 업로드 주소 하나의 기록. 사진을 지워도 이 줄은 남는다.
 * 하루 개수는 이 줄로 세서 올렸다 지우기를 되풀이해도 늘지 않고, 주소가 끝난 뒤 사진 줄이 없으면 그 열쇠의 파일을
 * 한 번 더 지운다. 지운 뒤 남은 주소로 올린 파일이 아무 줄 없이 남지 않게 하려는 것이다.
 * 회원을 외래 키로 걸지 않는다. 탈퇴한 뒤에도 하루가 지날 때까지 남아 그 사이 올라온 파일을 지워야 한다.
 */
@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Table(name = "media_upload_grant", indexes = {
	@Index(name = "idx_upload_grant_member_issued", columnList = "member_id, kind, issued_at"),
	@Index(name = "idx_upload_grant_swept_expires", columnList = "swept, expires_at"),
	@Index(name = "idx_upload_grant_issued", columnList = "issued_at")
})
public class MediaUploadGrant {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "member_id", nullable = false)
	private Long memberId;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 10)
	private MediaKind kind;

	@Column(name = "object_key", nullable = false, length = 120)
	private String objectKey;

	@Column(name = "thumb_key", nullable = false, length = 120)
	private String thumbKey;

	@Column(name = "issued_at", nullable = false)
	private Instant issuedAt;

	// 업로드 주소가 끝나는 때. 이 뒤로는 그 열쇠에 아무도 올리지 못한다
	@Column(name = "expires_at", nullable = false)
	private Instant expiresAt;

	// 주소가 끝난 뒤 남은 파일을 확인했는지
	@Column(nullable = false)
	private boolean swept;

	public MediaUploadGrant(Long memberId, MediaKind kind, String objectKey, String thumbKey, Instant issuedAt,
		Instant expiresAt) {
		this.memberId = memberId;
		this.kind = kind;
		this.objectKey = objectKey;
		this.thumbKey = thumbKey;
		this.issuedAt = issuedAt;
		this.expiresAt = expiresAt;
	}

	public void markSwept() {
		this.swept = true;
	}
}
