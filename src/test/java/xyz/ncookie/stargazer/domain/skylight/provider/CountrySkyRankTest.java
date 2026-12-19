package xyz.ncookie.stargazer.domain.skylight.provider;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import xyz.ncookie.stargazer.domain.skylight.model.CountryRank;

/**
 * 클래스패스의 실제 나라별 순위표를 읽는다. 표를 다시 만들면 값이 바뀔 수 있다.
 * 일본의 첫 칸 상한은 0.1406, 둘째 칸은 0.17701, 99번째 칸은 29.444, 마지막 칸은 73.114다.
 */
class CountrySkyRankTest {

	private static CountrySkyRank rank;

	@BeforeAll
	static void load() {
		long start = System.nanoTime();
		rank = new CountrySkyRank();
		System.out.printf("나라별 순위표 %d개 나라를 %d ms에 읽었다%n", rank.countryCount(),
			(System.nanoTime() - start) / 1_000_000);
	}

	@Test
	@DisplayName("표의 나라를 모두 읽는다")
	void loadsAllCountries() {
		assertThat(rank.countryCount()).isEqualTo(232);
	}

	@Test
	@DisplayName("도쿄 도심은 일본에서 가장 밝은 축이고, 같은 일본이라도 어두운 하늘은 1에 가깝다")
	void japan() {
		assertThat(rank.find(35.68, 139.76, 50.0)).contains(new CountryRank("JPN", "일본", 100));
		// 홋카이도 시레토코 둘레
		assertThat(rank.find(44.05, 145.0, 0.15)).contains(new CountryRank("JPN", "일본", 2));
	}

	@Test
	@DisplayName("파리는 프랑스이고, 프랑스령 기아나는 본국과 따로 센다")
	void franceAndFrenchGuiana() {
		assertThat(rank.find(48.86, 2.35, 1.0)).get().extracting(CountryRank::name).isEqualTo("프랑스");
		assertThat(rank.find(4.93, -52.33, 1.0)).get().extracting(CountryRank::code, CountryRank::name)
			.containsExactly("GUF", "프랑스령 기아나");
	}

	@Test
	@DisplayName("태평양 한가운데는 어느 나라도 아니다")
	void openSea() {
		assertThat(rank.find(0, -150, 1.0)).isEmpty();
	}

	@Test
	@DisplayName("경계가 단순해져 땅 밖에 떨어진 바닷가는 가까운 나라로 보고, 그보다 먼 바다는 비운다")
	void shore() {
		// 이누보사키 등대. 실제로는 땅끝이지만 1:50m 경계에서 0.016도 떨어져 있다
		assertThat(rank.find(35.707, 140.868, 1.0)).get().extracting(CountryRank::name).isEqualTo("일본");
		// 같은 위도로 동쪽 바다. 경계에서 0.078도 떨어져 있다
		assertThat(rank.find(35.707, 140.95, 1.0)).isEmpty();
	}

	@Test
	@DisplayName("칸의 상한과 같으면 그 칸이고, 넘으면 다음 칸이며, 마지막 상한보다 밝으면 100이다")
	void boundaries() {
		assertThat(rank.find(35.68, 139.76, 0.1406)).get().extracting(CountryRank::rank).isEqualTo(1);
		assertThat(rank.find(35.68, 139.76, 0.1407)).get().extracting(CountryRank::rank).isEqualTo(2);
		assertThat(rank.find(35.68, 139.76, 29.444)).get().extracting(CountryRank::rank).isEqualTo(99);
		assertThat(rank.find(35.68, 139.76, 73.114)).get().extracting(CountryRank::rank).isEqualTo(100);
		assertThat(rank.find(35.68, 139.76, 500)).get().extracting(CountryRank::rank).isEqualTo(100);
	}

	@Test
	@DisplayName("상한이 자료의 바닥값으로 여러 칸 같은 나라는 그 값 이하의 땅이 모두 1이다")
	void dataFloor() {
		// 프랑스령 기아나는 앞의 25칸이 0.001이다
		assertThat(rank.find(4.93, -52.33, 0.001)).get().extracting(CountryRank::rank).isEqualTo(1);
		assertThat(rank.find(4.93, -52.33, 0.00105)).get().extracting(CountryRank::rank).isEqualTo(26);
	}
}
