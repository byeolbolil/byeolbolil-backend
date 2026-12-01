package xyz.ncookie.stargazer.domain.skylight.domain;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import xyz.ncookie.stargazer.domain.skylight.model.DarkerPlace;
import xyz.ncookie.stargazer.domain.skylight.model.ReachableCell;
import xyz.ncookie.stargazer.domain.skylight.model.SkyLight;

/**
 * 기준 좌표의 둘레에서 "가까운 순서로, 갈수록 더 어두운" 곳을 고른다.
 *
 * 거리 구간마다 그 안에서 가장 어두운 곳을 하나씩 고르고, 앞에서 고른 곳(처음에는 기준 좌표)보다 뚜렷하게 어둡지
 * 않으면 버린다. 그래서 답은 멀어질수록 어두워지는 계단이 되고, 어디까지 갈지는 사람이 고른다.
 * 근거와 버린 대안은 docs/SCORING.md의 "더 어두운 가까운 곳" 절에 있다.
 */
public final class DarkerPlaceFinder {

	// 정책: 찾는 범위(km, 직선거리)를 따로 받지 않을 때의 값. 근거 자료가 없다. 이동 시간 어림(도로 거리 1.3배,
	// 시속 60km)으로 약 2시간이다.
	public static final int DEFAULT_RADIUS_KM = 100;

	// 정책: 사람이 고를 수 있는 범위(km). 10km보다 좁으면 격자 칸(약 0.9km)이 몇 개 남지 않고, 200km면 남한
	// 본토 거의 어디서든 끝까지 닿는다.
	public static final int MIN_RADIUS_KM = 10;
	public static final int MAX_RADIUS_KM = 200;

	// 정책: 거리 구간을 범위에 대한 비로 둔다. 근거 자료가 없다. 범위가 100km이면 10, 25, 50, 100km이고, 이동 시간
	// 어림으로 약 15분, 30분, 1시간, 2시간이다. 마지막 구간이 범위 자체라, 마지막 답은 범위 안에서 가장 어두운 곳이다.
	static final double[] BAND_FRACTIONS = {0.1, 0.25, 0.5, 1.0};

	// 두 곳의 하늘 밝기가 이만큼(mag/arcsec²)보다 적게 다르면 같은 어둡기로 본다. 하늘 밝기를 재는 데 널리 쓰는
	// Sky Quality Meter의 정밀도다. Unihedron, "SQM-L Instruction sheet": "The absolute precision of each meter is
	// believed to be ±10% (±0.10 mag/arcsec²)." http://unihedron.com/projects/sqm-l/Instruction_sheet.pdf
	// 재서 가릴 수 없는 차이를 "더 어둡다"고 말하지 않으려는 것이다. 이 값을 경계로 쓰는 것은 정책이다.
	static final double DISTINCT_MAGNITUDE = 0.10;

	// 등급 차이를 밝기의 비로 옮긴 값. 등급의 정의(Pogson)에서 밝기 비 = 10^(0.4 x 등급 차)
	static final double DISTINCT_RATIO = Math.pow(10, 0.4 * DISTINCT_MAGNITUDE);

	// 어둡기가 같은 곳끼리는 차를 댈 자리가 있는 곳, 작은 도로가 지나는 곳, 가까운 곳의 순서로 앞에 둔다(정책).
	// 주차장과 전망대는 조건이 아니라 가산점이다. 큰 도로는 지나는 차의 불빛이 잦다.
	private static final Comparator<Candidate> PREFERENCE = Comparator
		.comparing((Candidate c) -> !c.cell().hasAmenity())
		.thenComparing(c -> !c.cell().smallRoad())
		.thenComparingDouble(Candidate::distanceKm);

	private DarkerPlaceFinder() {
	}

	/** 후보 한 칸과 그 자리의 불빛, 기준 좌표에서의 직선거리 */
	public record Candidate(ReachableCell cell, SkyLight sky, double distanceKm) {
	}

	/** 범위 안의 거리 구간(km). 가까운 것부터, 마지막은 범위 자체다 */
	static int[] bandsKm(int radiusKm) {
		int[] bands = new int[BAND_FRACTIONS.length];
		for (int i = 0; i < bands.length; i++) {
			bands[i] = (int) Math.max(1, Math.round(radiusKm * BAND_FRACTIONS[i]));
		}
		return bands;
	}

	/** 기본 범위로 찾는다 */
	public static List<DarkerPlace> find(double originSkyBrightness, List<Candidate> candidates) {
		return find(originSkyBrightness, candidates, DEFAULT_RADIUS_KM);
	}

	/**
	 * @param originSkyBrightness 기준 좌표의 하늘 밝기(ALR)
	 * @param candidates          차로 닿을 수 있고 둘레가 밝지 않은 칸
	 * @param radiusKm            찾는 범위(km, 직선거리)
	 * @return 가까운 구간의 답부터. 기준 좌표보다 뚜렷하게 어두운 곳이 없으면 비어 있다
	 */
	public static List<DarkerPlace> find(double originSkyBrightness, List<Candidate> candidates, int radiusKm) {
		List<DarkerPlace> places = new ArrayList<>();
		double reference = totalBrightness(originSkyBrightness);
		for (int bandKm : bandsKm(radiusKm)) {
			List<Candidate> inBand = candidates.stream().filter(c -> c.distanceKm() <= bandKm).toList();
			if (inBand.isEmpty()) {
				continue;
			}
			double darkest = inBand.stream()
				.mapToDouble(c -> totalBrightness(c.sky().skyBrightness())).min().getAsDouble();
			if (darkest * DISTINCT_RATIO > reference) {
				continue;
			}
			Candidate pick = inBand.stream()
				.filter(c -> totalBrightness(c.sky().skyBrightness()) <= darkest * DISTINCT_RATIO)
				.min(PREFERENCE).orElseThrow();
			places.add(new DarkerPlace(pick.cell(), pick.sky(), pick.distanceKm(), bandKm));
			reference = totalBrightness(pick.sky().skyBrightness());
		}
		return places;
	}

	/**
	 * 자연 밤하늘을 1로 둔 하늘 전체의 밝기. ALR이 인공 밝기를 자연 밝기로 나눈 값이므로 둘을 더하면 1 + ALR이다
	 * (Duriscoe et al., JQSRT 214, 133 (2018)의 ALR 정의). 눈과 측정기가 보는 것은 이 합이다.
	 */
	static double totalBrightness(double skyBrightness) {
		return 1 + skyBrightness;
	}
}
