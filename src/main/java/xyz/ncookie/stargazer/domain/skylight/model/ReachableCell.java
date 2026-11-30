package xyz.ncookie.stargazer.domain.skylight.model;

/**
 * 차로 닿을 수 있는 격자 한 칸. OpenStreetMap의 도로에서 미리 뽑아 둔 값이다(scripts/lightpollution/access_grid.py).
 *
 * @param latitude  칸을 대표하는 지점의 위도. 칸의 가운데가 아니라 주차장이나 도로 위의 한 점이다
 * @param longitude 대표 지점의 경도
 * @param network   길로 이어진 칸끼리 같은 번호다. 배를 타야 닿는 섬은 뭍과 번호가 다르다
 * @param smallRoad 작은 도로(지방도보다 아래)가 지나는지
 * @param parking   주차장이 있는지
 * @param viewpoint 전망대가 있는지
 */
public record ReachableCell(
	double latitude, double longitude, int network, boolean smallRoad, boolean parking, boolean viewpoint) {

	/** 차를 대거나 머물 자리가 따로 있는지 */
	public boolean hasAmenity() {
		return parking || viewpoint;
	}
}
