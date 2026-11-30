package xyz.ncookie.stargazer.domain.skylight.model;

/**
 * 기준 좌표보다 어두우면서 차로 닿을 수 있는 곳 하나.
 *
 * @param cell       그 자리와, 길가에 무엇이 있는지
 * @param sky        그 자리의 하늘 밝기와 둘레의 불빛
 * @param distanceKm 기준 좌표에서의 직선거리
 * @param withinKm   어느 거리 구간의 답인지. 이 거리 안에서 가장 어두운 곳이라는 뜻이다
 */
public record DarkerPlace(ReachableCell cell, SkyLight sky, double distanceKm, int withinKm) {
}
