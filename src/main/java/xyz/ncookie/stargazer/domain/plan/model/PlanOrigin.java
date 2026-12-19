package xyz.ncookie.stargazer.domain.plan.model;

/**
 * 이동 시간을 셈하는 출발지.
 *
 * @param name 사람이 붙인 이름. 없으면 null
 */
public record PlanOrigin(double latitude, double longitude, String name) {
}
