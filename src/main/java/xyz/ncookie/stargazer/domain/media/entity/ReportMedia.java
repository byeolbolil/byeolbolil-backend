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
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import xyz.ncookie.stargazer.domain.member.entity.Member;
import xyz.ncookie.stargazer.domain.report.entity.ObservationReport;

/**
 * 관측 후기에 붙은 사진이나 영상 하나. 바이트는 저장소(R2)에 있고 여기에는 열쇠와 촬영 정보, 그때의 장비만 둔다.
 * 장비는 고른 묶음을 가리키지 않고 값을 옮겨 적는다. 묶음을 고치거나 지워도 이 사진의 표시는 그대로다.
 */
@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Table(name = "observation_report_photo", indexes = {
	@Index(name = "idx_report_photo_report", columnList = "report_id"),
	@Index(name = "idx_report_photo_member_created", columnList = "member_id, created_at"),
	@Index(name = "idx_report_photo_status_created", columnList = "status, created_at")
})
public class ReportMedia {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "report_id", nullable = false)
	private ObservationReport report;

	// 올린 사람. 후기의 작성자와 같지만 하루 개수를 세고 탈퇴할 때 지우려고 따로 둔다
	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "member_id", nullable = false)
	private Member member;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 10)
	private MediaKind kind;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 10)
	private MediaStatus status;

	// 신고가 쌓여 가린 것. 관리자가 되살리면 false로 돌아간다
	@Column(nullable = false)
	private boolean hidden;

	@Column(name = "flag_count", nullable = false)
	private int flagCount;

	// 저장소의 열쇠. 사진은 긴 변 2048px JPEG, 영상은 받은 원본이다
	@Column(name = "object_key", nullable = false, length = 120)
	private String objectKey;

	// 목록에 쓰는 작은 사진. 사진은 긴 변 480px로 줄인 것, 영상은 브라우저가 뜬 첫 화면이다
	@Column(name = "thumb_key", nullable = false, length = 120)
	private String thumbKey;

	@Column(name = "content_type", nullable = false, length = 40)
	private String contentType;

	@Column(name = "size_bytes", nullable = false)
	private long sizeBytes;

	@Column(name = "thumb_size_bytes", nullable = false)
	private long thumbSizeBytes;

	private int width;

	private int height;

	// 영상의 길이(초). 브라우저가 읽어 보낸 값이다. 서버는 영상을 열어 보지 않는다
	@Column(name = "duration_seconds")
	private Double durationSeconds;

	@Column(length = 40)
	private String camera;

	@Column(name = "lens_model", length = 40)
	private String lensModel;

	private Integer iso;

	@Column(name = "exposure_seconds")
	private Double exposureSeconds;

	@Column(name = "f_number")
	private Double fNumber;

	@Column(name = "focal_length_mm")
	private Double focalLengthMm;

	@Column(name = "gear_name", length = 40)
	private String gearName;

	@Column(name = "gear_body", length = 40)
	private String gearBody;

	@Column(name = "gear_lens", length = 40)
	private String gearLens;

	@Column(name = "gear_extras", length = 40)
	private String gearExtras;

	@Column(name = "created_at", nullable = false)
	private Instant createdAt;

	@Column(name = "completed_at")
	private Instant completedAt;

	public ReportMedia(ObservationReport report, Member member, MediaKind kind, String objectKey, String thumbKey,
		String contentType, long sizeBytes, long thumbSizeBytes, int width, int height, Double durationSeconds,
		ShotInfo shot, GearSnapshot gear, Instant now) {
		this.report = report;
		this.member = member;
		this.kind = kind;
		this.status = MediaStatus.PENDING;
		this.objectKey = objectKey;
		this.thumbKey = thumbKey;
		this.contentType = contentType;
		this.sizeBytes = sizeBytes;
		this.thumbSizeBytes = thumbSizeBytes;
		this.width = width;
		this.height = height;
		this.durationSeconds = durationSeconds;
		this.camera = shot.camera();
		this.lensModel = shot.lens();
		this.iso = shot.iso();
		this.exposureSeconds = shot.exposureSeconds();
		this.fNumber = shot.fNumber();
		this.focalLengthMm = shot.focalLengthMm();
		this.gearName = gear.name();
		this.gearBody = gear.body();
		this.gearLens = gear.lens();
		this.gearExtras = gear.extras();
		this.createdAt = now;
	}

	public boolean isReady() {
		return status == MediaStatus.READY;
	}

	/** 남에게 보이는지. 완료됐고 가려지지 않은 것이다 */
	public boolean isVisible() {
		return isReady() && !hidden;
	}

	public void complete(Instant now) {
		this.status = MediaStatus.READY;
		this.completedAt = now;
	}

	/** 관리자가 되살린다. 쌓인 신고는 비운다 */
	public void restore() {
		this.hidden = false;
		this.flagCount = 0;
	}

	public GearSnapshot gear() {
		return new GearSnapshot(gearName, gearBody, gearLens, gearExtras);
	}

	public ShotInfo shot() {
		return new ShotInfo(camera, lensModel, iso, exposureSeconds, fNumber, focalLengthMm);
	}

	/** 사진 파일에서 읽은 촬영 정보. 위치는 받지 않는다. 비어 있는 값은 null이다 */
	public record ShotInfo(String camera, String lens, Integer iso, Double exposureSeconds, Double fNumber,
		Double focalLengthMm) {

		public static final ShotInfo EMPTY = new ShotInfo(null, null, null, null, null, null);

		public boolean isEmpty() {
			return camera == null && lens == null && iso == null && exposureSeconds == null && fNumber == null
				&& focalLengthMm == null;
		}
	}

	/** 올릴 때 고른 장비 묶음의 그때 값. 고르지 않았으면 모두 null이다 */
	public record GearSnapshot(String name, String body, String lens, String extras) {

		public static final GearSnapshot NONE = new GearSnapshot(null, null, null, null);

		public boolean isEmpty() {
			return name == null;
		}
	}
}
