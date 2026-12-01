package xyz.ncookie.stargazer.domain.bookmark.entity;

import java.util.Objects;

import org.hibernate.annotations.ColumnDefault;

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
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import xyz.ncookie.stargazer.domain.bookmark.exception.BookmarkErrorCode;
import xyz.ncookie.stargazer.domain.bookmark.exception.BookmarkException;
import xyz.ncookie.stargazer.domain.member.entity.Member;
import xyz.ncookie.stargazer.domain.spot.entity.ObservationSpot;

@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Table(uniqueConstraints = @UniqueConstraint(columnNames = {"member_id", "spot_id"}))
public class Bookmark {

	private static final double EARTH_RADIUS_METERS = 6_371_000.0;

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "member_id", nullable = false)
	private Member member;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false)
	private BookmarkType type;

	// 서비스에 등록된 명소일 경우 (Nullable)
	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "spot_id")
	private ObservationSpot spot;

	// 사용자 정의 장소일 경우 (Spot이 null일 때 사용)
	private String customName;
	private Double latitude;
	private Double longitude;
	private String address;

	@Column(length = 500, nullable = true)
	private String memo;

	// 좋은 밤 알림을 이 장소에 대해 보낼지. 저장하면 켜진 채로 시작한다.
	// ddl-auto가 컬럼을 더할 때 기존 행이 꺼짐(0)으로 채워지지 않게 DB 기본값을 둔다.
	// docs/decisions.md 2026-12-01 "저장한 장소마다 알림을 켜고 끈다"
	@ColumnDefault("1")
	@Column(nullable = false)
	private boolean alertEnabled = true;

	@Builder
	public Bookmark(Member member, BookmarkType type, ObservationSpot spot, String customName, Double latitude, Double longitude, String address, String memo) {

		if (type == BookmarkType.SPOT && spot == null) {
			throw new BookmarkException(BookmarkErrorCode.INVALID_BOOKMARK_TYPE, "SPOT 타입은 spot 정보가 필수입니다.");
		}
		if (type == BookmarkType.CUSTOM && (latitude == null || longitude == null || address == null)) {
			throw new BookmarkException(BookmarkErrorCode.INVALID_BOOKMARK_TYPE, "CUSTOM 타입은 좌표, 주소 등의 정보가 필수입니다.");
		}

		this.member = member;
		this.type = type;
		this.spot = spot;
		this.customName = customName;
		this.latitude = latitude;
		this.longitude = longitude;
		this.address = address;
		this.memo = memo;
	}

	public boolean isOwner(Long memberId) {

		return Objects.equals(getMemberId(), memberId);
	}

	public void updateBookmark(String name, String memo) {
		this.customName = name;
		this.memo = memo;
	}

	public void changeAlert(boolean enabled) {
		this.alertEnabled = enabled;
	}

	/**
	 * 북마크의 이름 반환
	 * SPOT 타입: customName이 있으면 customName, 없으면 spot의 title
	 * CUSTOM 타입: customName
	 */
	public String getName() {
		if (spot != null) {
			return customName != null ? customName : spot.getTitle();
		}
		return customName;
	}

	public Double getLatitude() {
		if (spot != null) {
			return spot.getLatitude();
		}
		return latitude;
	}

	public Double getLongitude() {
		if (spot != null) {
			return spot.getLongitude();
		}
		return longitude;
	}

	public String getAddress() {
		if (spot != null) {
			return spot.getAddress();
		}
		return address;
	}

	/**
	 * 이 북마크의 위치가 주어진 좌표에서 meters 안에 있는지. 지구를 반지름 6371km의 구로 본 대권 거리로 잰다.
	 * 수십 미터를 가리는 데에는 타원체와의 차이가 0.5%를 넘지 않아 충분하다.
	 */
	public boolean isWithin(double lat, double lon, double meters) {
		Double myLat = getLatitude();
		Double myLon = getLongitude();
		if (myLat == null || myLon == null) {
			return false;
		}
		return distanceMeters(myLat, myLon, lat, lon) <= meters;
	}

	static double distanceMeters(double lat1, double lon1, double lat2, double lon2) {
		double dLat = Math.toRadians(lat2 - lat1);
		double dLon = Math.toRadians(lon2 - lon1);
		double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
			+ Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2)) * Math.sin(dLon / 2) * Math.sin(dLon / 2);
		return 2 * EARTH_RADIUS_METERS * Math.asin(Math.min(1.0, Math.sqrt(a)));
	}

	private Long getMemberId() {

		return this.member.getId();
	}
}
