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
 * 한 사람이 다녀온 하룻밤의 후기. 명소 하나나 좌표 하나에 붙는다.
 * 명소 후기는 한 사람이 한 명소의 한 밤에 하나만 남기고, 좌표 후기는 한 사람이 같은 밤 1km 안에 하나만 남긴다
 * (ReportDomainService). 다시 남기면 같은 줄을 고쳐 쓰므로 id가 그대로다. 사진은 이 id를 가리킨다.
 */
@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Table(name = "observation_report",
	uniqueConstraints = @UniqueConstraint(
		name = "uk_observation_report_member_spot_night", columnNames = {"member_id", "spot_id", "night_date"}),
	indexes = {
		@Index(name = "idx_observation_report_spot_night", columnList = "spot_id, night_date"),
		@Index(name = "idx_observation_report_shown", columnList = "shown_latitude, shown_longitude"),
		@Index(name = "idx_observation_report_created", columnList = "created_at"),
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

	// 좌표 후기는 비어 있다. 컬럼을 나중에 비울 수 있게 바꿨으므로 예전 DB는 data.sql이 고친다
	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "spot_id")
	private ObservationSpot spot;

	// 후기를 남긴 자리. 명소 후기는 명소 좌표이고 data.sql이 시작할 때마다 명소 좌표로 맞춘다.
	// 정확한 위치를 공개하지 않은 후기도 있으므로 남에게 보내는 응답에는 이 값을 싣지 않고 shown*을 쓴다
	private Double latitude;

	private Double longitude;

	// 남에게 보이는 자리. 명소 후기와 위치를 공개한 좌표 후기는 위와 같고, 공개하지 않은 좌표 후기는 칸의 가운데다(ReportLocation)
	@Column(name = "shown_latitude")
	private Double shownLatitude;

	@Column(name = "shown_longitude")
	private Double shownLongitude;

	// 좌표 후기의 정확한 위치를 남에게 보여 줄지. 기본은 끔이다. 명소 후기는 쓰지 않고 늘 false다
	@Column(name = "location_public", nullable = false)
	private boolean locationPublic;

	// 붙은 사진이 신고로 가려져 정확한 위치를 남에게서 거둔 것. 작성자가 공개로 두어도 이 값이 켜져 있으면 숨긴다.
	// 관리자가 가려진 사진을 모두 되살리면 꺼진다(docs/decisions.md 2026-11-29 "좌표 후기의 남용 막기")
	@Column(name = "location_withheld", nullable = false)
	private boolean locationWithheld;

	// 좌표 후기가 어디쯤인지 알려 주는 행정구역 이름(예: "강릉시 왕산면"). 저장할 때 찾고, 찾지 못하면 비어 있다
	@Column(name = "area_name", length = 100)
	private String areaName;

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

	/** 명소 후기. 자리는 명소 좌표다 */
	public ObservationReport(Member member, ObservationSpot spot, LocalDate nightDate,
		ReportOutcome outcome, Set<ReportCondition> conditions, String text, Instant now) {
		this.member = member;
		this.spot = spot;
		this.nightDate = nightDate;
		this.createdAt = now;
		this.latitude = spot.getLatitude();
		this.longitude = spot.getLongitude();
		this.shownLatitude = latitude;
		this.shownLongitude = longitude;
		rewrite(outcome, conditions, text, now);
	}

	/** 좌표 후기 */
	public static ObservationReport at(Member member, double latitude, double longitude, boolean locationPublic,
		String areaName, LocalDate nightDate, ReportOutcome outcome, Set<ReportCondition> conditions, String text,
		Instant now) {
		ObservationReport report = new ObservationReport();
		report.member = member;
		report.nightDate = nightDate;
		report.createdAt = now;
		report.moveTo(latitude, longitude, areaName);
		report.changeLocationPublic(locationPublic);
		report.rewrite(outcome, conditions, text, now);
		return report;
	}

	public boolean isSpotReport() {
		return spot != null;
	}

	/** 남에게 정확한 자리가 보이는지. 명소 후기는 명소 좌표이므로 늘 보인다 */
	public boolean isLocationShown() {
		return isSpotReport() || (locationPublic && !locationWithheld);
	}

	/** 좌표 후기의 자리를 옮긴다. 지역 이름도 새 자리의 것으로 바꾼다. 명소 후기에는 부르지 않는다 */
	public void moveTo(double latitude, double longitude, String areaName) {
		requireCoordinateReport();
		this.latitude = latitude;
		this.longitude = longitude;
		this.areaName = areaName;
		refreshShown();
	}

	/** 좌표 후기의 정확한 위치 공개 여부를 바꾼다 */
	public void changeLocationPublic(boolean locationPublic) {
		requireCoordinateReport();
		this.locationPublic = locationPublic;
		refreshShown();
	}

	/** 신고로 정확한 위치를 거둔다. 명소 후기는 명소 좌표라 그대로 둔다 */
	public void withholdLocation() {
		if (isSpotReport()) {
			return;
		}
		this.locationWithheld = true;
		refreshShown();
	}

	/** 거둔 위치를 되돌린다. 작성자가 고른 공개 여부를 다시 따른다 */
	public void releaseLocation() {
		if (isSpotReport()) {
			return;
		}
		this.locationWithheld = false;
		refreshShown();
	}

	/** 저장할 때 찾지 못한 지역 이름을 나중에 채운다 */
	public void fillAreaName(String areaName) {
		requireCoordinateReport();
		this.areaName = areaName;
	}

	private void refreshShown() {
		if (latitude == null || longitude == null) {
			return;
		}
		boolean shown = isLocationShown();
		this.shownLatitude = shown ? latitude : ReportLocation.cellCenter(latitude);
		this.shownLongitude = shown ? longitude : ReportLocation.cellCenter(longitude);
	}

	private void requireCoordinateReport() {
		if (spot != null) {
			throw new IllegalStateException("명소 후기의 자리는 명소 좌표다. reportId=" + id);
		}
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
