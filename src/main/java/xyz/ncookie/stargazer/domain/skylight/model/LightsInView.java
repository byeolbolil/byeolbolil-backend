package xyz.ncookie.stargazer.domain.skylight.model;

/**
 * 한 칸(약 300m)에서 지형 너머로 직접 보이는 먼 불빛의 지수. 명소의 lights_in_view와 같은 식(scripts/lightpollution/terrain.py)을
 * 칸 안 100m 칸마다 빠르게 계산한 값이라 명소의 값보다 거칠다(scripts/lightpollution/lights_grid.py).
 *
 * @param median 칸 안 100m 칸 값의 중앙값. 칸의 대표값이다
 * @param max    칸 안 100m 칸 값의 최댓값. 칸 안에서 자리를 잘못 고르면 이만큼 보인다
 */
public record LightsInView(double median, double max) {
}
