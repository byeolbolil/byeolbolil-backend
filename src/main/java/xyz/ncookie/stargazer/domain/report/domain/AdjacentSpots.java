package xyz.ncookie.stargazer.domain.report.domain;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import xyz.ncookie.stargazer.domain.report.entity.ReportLocation;

/**
 * 명소 바로 옆에 남긴 좌표 후기를 그 명소의 후기로 셈하는 규칙. 저장된 후기는 그대로 두고 읽을 때만 가른다
 * (docs/decisions.md 2026-12-03 "명소 바로 옆의 좌표 후기").
 *
 * 후기의 정확한 자리에서 명소 좌표와 명소의 서는 자리들까지 잰 거리 가운데 가장 가까운 것이 ADJACENT_METERS 안이면
 * 그 명소의 후기다. 두 명소가 다 그 안이면 더 가까운 명소 하나에만 든다. 거리가 같으면 번호가 작은 명소다.
 * 정확한 자리를 남에게 보이지 않는 후기는 셈하지 않는다. 명소 이름이 붙으면 그 명소의 300m 안이라는 것이 드러나기 때문이다.
 * 넘겨받는 명소는 후기를 받는 곳(보여 주는 열린 관측지)만이어야 한다. 고르는 것은 부르는 쪽(Application)이다.
 */
public final class AdjacentSpots {

	// 정책: 좌표 후기를 명소의 후기로 셈하는 거리(m). 주차장 둘레에서 지도를 눌러 남긴 후기는 들고,
	// 이웃한 다른 자리의 후기는 들지 않을 만큼으로 정했다. 문헌에서 온 값이 아니라 운영 정책이다
	// (docs/decisions.md 2026-12-03 "명소 바로 옆의 좌표 후기")
	public static final double ADJACENT_METERS = 300;

	private static final double METERS_PER_DEGREE_LAT = 111_320;

	/** 후기를 받는 명소 하나와 거리를 재는 자리들(명소 좌표와 서는 자리) */
	public record Spot(Long id, String title, double latitude, double longitude, List<double[]> points) {
	}

	/** 셈할지 가를 좌표 후기 하나. locationShown이 거짓이면 늘 어느 명소에도 들지 않는다 */
	public record Candidate(Long reportId, double latitude, double longitude, boolean locationShown) {
	}

	private record Anchor(Spot spot, double latitude, double longitude) {
	}

	private final Map<Long, Spot> spots = new HashMap<>();
	// 위도 순으로 늘어놓아, 한 후기에서 위도로 300m 안쪽의 자리만 잰다
	private final List<Anchor> anchors = new ArrayList<>();

	private AdjacentSpots(Collection<Spot> spots) {
		for (Spot spot : spots) {
			this.spots.put(spot.id(), spot);
			anchors.add(new Anchor(spot, spot.latitude(), spot.longitude()));
			for (double[] point : spot.points()) {
				anchors.add(new Anchor(spot, point[0], point[1]));
			}
		}
		anchors.sort(Comparator.comparingDouble(Anchor::latitude));
	}

	public static AdjacentSpots of(Collection<Spot> spots) {
		return new AdjacentSpots(spots);
	}

	public Optional<Spot> spot(Long spotId) {
		return Optional.ofNullable(spots.get(spotId));
	}

	/** 이 좌표 후기가 셈해지는 명소. 없으면 비어 있다 */
	public Optional<Spot> spotOf(Candidate candidate) {
		if (!candidate.locationShown()) {
			return Optional.empty();
		}
		return nearest(candidate.latitude(), candidate.longitude());
	}

	/** 정확한 자리에서 ADJACENT_METERS 안의 가장 가까운 명소 */
	Optional<Spot> nearest(double latitude, double longitude) {
		double latSpan = latitudeSpan();
		int from = firstAtOrAbove(latitude - latSpan);
		Spot best = null;
		double bestMeters = Double.MAX_VALUE;
		for (int i = from; i < anchors.size() && anchors.get(i).latitude() <= latitude + latSpan; i++) {
			Anchor anchor = anchors.get(i);
			double meters = ReportLocation.distanceKm(latitude, longitude, anchor.latitude(), anchor.longitude()) * 1000;
			if (meters > ADJACENT_METERS) {
				continue;
			}
			if (meters < bestMeters || (meters == bestMeters && anchor.spot().id() < best.id())) {
				best = anchor.spot();
				bestMeters = meters;
			}
		}
		return Optional.ofNullable(best);
	}

	/**
	 * 이 명소들에 셈해질 수 있는 후기를 DB에서 좁혀 찾을 자리들. 명소 좌표와 서는 자리마다 [위도, 경도]다.
	 * 실제로 셈할지는 spotOf가 모든 명소를 놓고 다시 가른다.
	 */
	public List<double[]> anchorsOf(Set<Long> spotIds) {
		List<double[]> result = new ArrayList<>();
		for (Anchor anchor : anchors) {
			if (spotIds.contains(anchor.spot().id())) {
				result.add(new double[] {anchor.latitude(), anchor.longitude()});
			}
		}
		return result;
	}

	/** DB에서 좁힐 때 쓰는 위도 폭(도). 거리보다 조금 넉넉하다 */
	public static double latitudeSpan() {
		return ADJACENT_METERS * 1.01 / METERS_PER_DEGREE_LAT;
	}

	/** DB에서 좁힐 때 쓰는 경도 폭(도). 이 자리들 가운데 가장 높은 위도에서 잰 값이라 모든 자리에 넉넉하다 */
	public static double longitudeSpan(List<double[]> anchors) {
		double maxAbsLat = anchors.stream().mapToDouble(a -> Math.abs(a[0])).max().orElse(0);
		return latitudeSpan() / Math.max(0.01, Math.cos(Math.toRadians(maxAbsLat)));
	}

	private int firstAtOrAbove(double latitude) {
		int low = 0;
		int high = anchors.size();
		while (low < high) {
			int mid = (low + high) >>> 1;
			if (anchors.get(mid).latitude() < latitude) {
				low = mid + 1;
			} else {
				high = mid;
			}
		}
		return low;
	}
}
