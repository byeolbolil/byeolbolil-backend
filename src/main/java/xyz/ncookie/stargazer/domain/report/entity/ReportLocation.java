package xyz.ncookie.stargazer.domain.report.entity;

/**
 * 후기의 자리를 남에게 얼마나 보여 줄지 정하는 계산. 정확한 위치를 공개하지 않은 좌표 후기는 좌표가 든 칸의 가운데를
 * 그 후기의 자리로 삼고, 근처 찾기와 거리와 지도 레이어가 모두 이 자리만 쓴다. 정확한 좌표로 걸러 내면 중심을 조금씩
 * 옮겨 가며 물어 반경의 경계로 자리를 좁혀 낼 수 있어서다(docs/decisions.md 2026-11-29 "근처 후기와 좌표 후기").
 */
public final class ReportLocation {

	// 정책: 공개하지 않은 자리를 뭉개는 칸의 크기. 위도로 약 2.2km, 한국의 경도로 약 1.8km다.
	// 주차장이나 집 한 채를 가려낼 수 없고, 근처 5km 안에 드는지는 크게 틀리지 않을 만큼으로 정했다. 근거 자료는 없다
	public static final double HIDDEN_CELL_DEGREES = 0.02;

	private static final double EARTH_RADIUS_KM = 6371.0;

	private ReportLocation() {
	}

	/** 그 값이 든 칸의 가운데. 칸의 경계는 위쪽 칸에 든다. 소수 넷째 자리로 맞춘다 */
	public static double cellCenter(double degrees) {
		// 37.64 / 0.02가 1881.999...로 나와 아래 칸으로 떨어지지 않게 아주 작은 값을 더해 내린다
		double center = (Math.floor(degrees / HIDDEN_CELL_DEGREES + 1e-9) + 0.5) * HIDDEN_CELL_DEGREES;
		return Math.round(center * 10_000) / 10_000.0;
	}

	/** 두 점 사이의 거리(km). 지구를 구로 본 대권 거리다 */
	public static double distanceKm(double lat1, double lon1, double lat2, double lon2) {
		double dLat = Math.toRadians(lat2 - lat1);
		double dLon = Math.toRadians(lon2 - lon1);
		double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
			+ Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2)) * Math.sin(dLon / 2) * Math.sin(dLon / 2);
		return 2 * EARTH_RADIUS_KM * Math.asin(Math.min(1, Math.sqrt(a)));
	}

	/** 화면에 적는 대략의 거리. 1km 단위로 올리고, 가장 가까워도 1km다 */
	public static int approxKm(double distanceKm) {
		return (int) Math.max(1, Math.ceil(distanceKm - 1e-9));
	}
}
