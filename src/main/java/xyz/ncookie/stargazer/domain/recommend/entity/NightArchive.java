package xyz.ncookie.stargazer.domain.recommend.entity;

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
import xyz.ncookie.stargazer.domain.recommend.model.NightAssessment;
import xyz.ncookie.stargazer.domain.recommend.model.NightPattern;
import xyz.ncookie.stargazer.domain.recommend.model.RecommendationLevel;
import xyz.ncookie.stargazer.domain.spot.entity.ObservationSpot;
import xyz.ncookie.stargazer.domain.weather.model.ForecastSource;

/**
 * 그 밤에 엔진이 한 명소를 어떻게 평가했는지 적어 둔 것. 예보는 지금부터 앞쪽만 주기 때문에 지난 밤은 다시 평가할 수 없어서,
 * 관측 후기와 견주려면 그날 저녁에 적어 둬야 한다. 명소 하나의 한 밤에 한 줄이다.
 * 평가는 기본 추천 기준(RecommendationPolicy.DEFAULT)으로 한다.
 */
@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Table(name = "night_archive",
	uniqueConstraints = @UniqueConstraint(name = "uk_night_archive_spot_night", columnNames = {"spot_id", "night_date"}))
public class NightArchive {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "spot_id", nullable = false)
	private ObservationSpot spot;

	@Column(name = "night_date", nullable = false)
	private LocalDate nightDate;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 20)
	private RecommendationLevel level;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 30)
	private NightPattern pattern;

	// 추천 시간대. 맑은 구간이 없는 밤은 비어 있다
	private Instant bestStart;

	private Instant bestEnd;

	@Enumerated(EnumType.STRING)
	@Column(length = 20)
	private ForecastSource forecastSource;

	// 평가에 쓴 예보의 모델 실행 시각. 확인하지 못했으면 비어 있다
	private Instant forecastIssuedAt;

	// 그 밤에 겨울 통제 기간이라 추천 후보에서 빠졌는지. 평가는 그래도 적어 둔다
	@Column(nullable = false)
	private boolean closed;

	@Column(nullable = false)
	private Instant archivedAt;

	public NightArchive(ObservationSpot spot, LocalDate nightDate) {
		this.spot = spot;
		this.nightDate = nightDate;
	}

	/** 같은 밤을 다시 적으면 나중 평가로 덮어쓴다 */
	public void record(NightAssessment night, ForecastSource source, Instant issuedAt, boolean closed, Instant now) {
		this.level = night.level();
		this.pattern = night.pattern();
		this.bestStart = (night.bestWindow() != null) ? night.bestWindow().start() : null;
		this.bestEnd = (night.bestWindow() != null) ? night.bestWindow().end() : null;
		this.forecastSource = source;
		this.forecastIssuedAt = issuedAt;
		this.closed = closed;
		this.archivedAt = now;
	}
}
