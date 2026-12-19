package xyz.ncookie.stargazer.domain.skylight.model;

/**
 * 한 좌표의 하늘 밝기가 그 나라 땅에서 몇 번째 칸으로 어두운지.
 *
 * @param code ISO 3166-1 alpha-3에 가까운 Natural Earth의 ADM0_A3 코드. 따로 센 먼 땅은 그 땅의 코드다(GUF 등)
 * @param name 화면에 쓰는 한국어 나라 이름
 * @param rank 1~100. 1이면 그 나라 땅에서 가장 어두운 1% 안이고, 100이면 가장 밝은 1% 안이다
 */
public record CountryRank(String code, String name, int rank) {
}
