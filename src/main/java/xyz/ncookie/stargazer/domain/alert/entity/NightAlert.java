package xyz.ncookie.stargazer.domain.alert.entity;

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
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import xyz.ncookie.stargazer.domain.member.entity.Member;

/**
 * 보낸 좋은 밤 알림. 같은 사람, 같은 밤, 같은 종류는 한 줄뿐이라 같은 알림이 두 번 가지 않는다.
 * 취소 알림은 예고 줄의 장소와 주소를 다시 쓴다.
 */
@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Table(name = "night_alert",
	uniqueConstraints = @UniqueConstraint(
		name = "uk_night_alert_member_night_kind", columnNames = {"member_id", "night_date", "kind"}))
public class NightAlert {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "member_id", nullable = false)
	private Member member;

	// 그 밤이 시작한 날짜(NightDates)
	@Column(name = "night_date", nullable = false)
	private LocalDate nightDate;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 10)
	private NightAlertKind kind;

	// 알림 맨 앞에 적은 장소
	@Column(name = "place_name", nullable = false, length = 100)
	private String placeName;

	// 기준 등급 이상이었던 장소의 수. 취소 알림에서는 0이다
	@Column(name = "place_count", nullable = false)
	private int placeCount;

	// 알림을 누르면 여는 주소(프론트의 경로)
	@Column(nullable = false, length = 200)
	private String url;

	@Column(nullable = false)
	private Instant sentAt;

	public NightAlert(Member member, LocalDate nightDate, NightAlertKind kind, String placeName, int placeCount,
		String url, Instant sentAt) {
		this.member = member;
		this.nightDate = nightDate;
		this.kind = kind;
		this.placeName = placeName;
		this.placeCount = placeCount;
		this.url = url;
		this.sentAt = sentAt;
	}
}
