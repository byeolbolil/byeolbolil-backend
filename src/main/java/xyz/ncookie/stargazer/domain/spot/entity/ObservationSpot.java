package xyz.ncookie.stargazer.domain.spot.entity;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

import org.hibernate.annotations.BatchSize;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.FetchType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OrderColumn;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ObservationSpot {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(nullable = false, unique = true)
	private String title;           // 명소 이름 (예: 강릉 안반데기)

	@Column(nullable = false)
	private String address;         // 지번/도로명 주소 (네비게이션용)

	// --- 위치 정보 ---
	@Column(nullable = false)
	private Double latitude;        // 위도

	@Column(nullable = false)
	private Double longitude;       // 경도

	// --- 관측 관련 메타데이터 ---
	@Column(length = 1000)
	private String description;     // 소개글

	private Integer lightPollutionLevel; // 광해 등급 (Bortle Scale 1~9, 낮을수록 좋음) -> 수동 입력 시 유용

	// --- 편의 정보 (2026-11-27 결정, docs/decisions.md "명소 편의 정보") ---
	// 조사한 근거는 docs/issues/spots-amenities.md에 있고, 값은 data.sql이 원본이다
	@Enumerated(EnumType.STRING)
	@Column(length = 20)
	private RestroomStatus restroomStatus;   // 화장실

	@Column(length = 100)
	private String parkingNote;              // 주차 규모와 요금을 적은 짧은 글. 확인하지 못했으면 비어 있다

	@Enumerated(EnumType.STRING)
	@Column(length = 20)
	private OvernightPolicy overnightPolicy; // 차박과 야영, 취사

	private LocalDate amenitiesCheckedOn;    // 위 세 가지를 마지막으로 확인한 날

	private String thumbnailImage;  // 썸네일 이미지 URL

	// --- 분류와 안내 (2026-11-25 명소 목록 재선정) ---
	@Enumerated(EnumType.STRING)
	@Column(length = 20)
	private SpotKind kind;          // 열린 관측지인지 체험 시설인지

	@Enumerated(EnumType.STRING)
	@Column(length = 20)
	private SpotStatus status;      // 뺀 곳은 RETIRED

	private String viewpoint;       // 실제로 차를 대고 보는 지점의 이름 (예: 멍에전망대 주차장). 좌표가 가리키는 곳이다

	@Column(length = 500)
	private String guide;           // 가는 법과 주차

	@Column(length = 500)
	private String caution;         // 계절 폐쇄, 조명, 통제 같은 주의 사항

	// 1km보다 먼 곳의 불빛 가운데 지형에 가리지 않고 이 자리에서 직접 보이는 양의 지수.
	// scripts/lightpollution/terrain.py가 좌표와 고도 자료로 계산한 값을 data.sql에 적는다. 좌표를 고치면 다시 계산한다
	private Double lightsInView;

	// 길이 막히거나 주차장을 닫아 갈 수 없는 기간의 첫날과 마지막 날. 겨울마다 날짜가 달라서 그해의 날짜를 data.sql에 적는다.
	// 이 기간의 밤에는 추천 후보에서 뺀다. 통제가 없는 곳은 비어 있다
	private LocalDate closedFrom;
	private LocalDate closedUntil;

	// 올겨울 통제를 알린 공지의 제목과 주소. 지자체 발표나 국립공원공단 통제 안내처럼 그해의 통제를 직접 알린 글만 적는다.
	// 공지를 찾지 못해 예년 날짜로 잡은 기간이면 비어 있다. 화면은 공지가 있는 통제를 더 강하게 알린다
	@Column(length = 200)
	private String closureNoticeTitle;
	@Column(length = 500)
	private String closureNoticeUrl;

	// 참고 링크. 명소 목록을 통째로 읽는 일이 대부분이라 명소마다 따로 조회하지 않도록 묶어서 가져온다
	@ElementCollection(fetch = FetchType.EAGER)
	@CollectionTable(name = "observation_spot_link", joinColumns = @JoinColumn(name = "spot_id"))
	@OrderColumn(name = "position")
	@BatchSize(size = 100)
	private List<SpotLink> links = new ArrayList<>();

	// 이 명소 안에서 서서 보는 자리들. 첫 자리가 차를 대는 곳이다. 하나뿐인 곳은 비어 있다
	@ElementCollection(fetch = FetchType.EAGER)
	@CollectionTable(name = "observation_spot_point", joinColumns = @JoinColumn(name = "spot_id"))
	@OrderColumn(name = "position")
	@BatchSize(size = 100)
	private List<SpotPoint> points = new ArrayList<>();

	// 이 명소에서 별을 본 유튜브 영상. 찾지 못한 곳은 비어 있다
	@ElementCollection(fetch = FetchType.EAGER)
	@CollectionTable(name = "observation_spot_video", joinColumns = @JoinColumn(name = "spot_id"))
	@OrderColumn(name = "position")
	@BatchSize(size = 100)
	private List<SpotVideo> videos = new ArrayList<>();

	// 성격 태그. data.sql이 원본이고 매번 비우고 다시 채운다. 없는 곳은 비어 있다
	@ElementCollection(fetch = FetchType.EAGER)
	@CollectionTable(name = "observation_spot_tag", joinColumns = @JoinColumn(name = "spot_id"))
	@Enumerated(EnumType.STRING)
	@Column(name = "tag", nullable = false, length = 30)
	@BatchSize(size = 100)
	private Set<SpotTag> tags = EnumSet.noneOf(SpotTag.class);

	public RestroomStatus getRestroomStatus() {
		return restroomStatus != null ? restroomStatus : RestroomStatus.UNKNOWN;
	}

	public OvernightPolicy getOvernightPolicy() {
		return overnightPolicy != null ? overnightPolicy : OvernightPolicy.UNKNOWN;
	}

	/** 태그의 코드를 글자순으로 늘어놓은 것. 응답에는 늘 이 순서로 싣는다 */
	public List<String> getTagCodes() {
		return tags.stream().map(SpotTag::name).sorted().toList();
	}

	/** 컬럼을 더하기 전에 들어간 행은 값이 비어 있다. 비어 있으면 열린 관측지로 본다 */
	public SpotKind getKind() {
		return kind != null ? kind : SpotKind.OPEN_SITE;
	}

	public SpotStatus getStatus() {
		return status != null ? status : SpotStatus.ACTIVE;
	}

	public boolean isActive() {
		return getStatus() == SpotStatus.ACTIVE;
	}

	/** 밤 추천의 후보가 되는지. 지금 보여 주는 열린 관측지만 해당한다 */
	public boolean isRecommendable() {
		return isActive() && getKind() == SpotKind.OPEN_SITE;
	}

	public ObservationSpot(String title, Double latitude, Double longitude) {
		this.title = title;
		this.latitude = latitude;
		this.longitude = longitude;
	}
}
