package xyz.ncookie.stargazer.domain.spot.application;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import xyz.ncookie.stargazer.domain.spot.application.dto.SearchObservationSpotsCommand;
import xyz.ncookie.stargazer.domain.spot.dto.request.SearchObservationSpotsRequest;
import xyz.ncookie.stargazer.domain.spot.dto.response.ObservationSpotResponse;
import xyz.ncookie.stargazer.domain.spot.entity.SpotKind;
import xyz.ncookie.stargazer.support.IntegrationTestSupport;

/**
 * 이름이나 지역으로 명소 찾기. data.sql의 명소를 그대로 쓴다.
 */
class ObservationSpotSearchTest extends IntegrationTestSupport {

	@Autowired
	private ObservationSpotApplicationService observationSpotApplicationService;

	@Test
	@DisplayName("낱말이 모두 이름이나 주소에 든 명소를 찾는다")
	void everyWordMatchesNameOrAddress() {
		List<String> names = names(search("강릉 안반데기", null, null));
		assertThat(names).containsExactly("강릉 안반데기");

		// 이름의 낱말과 주소의 낱말을 섞어도 찾는다
		assertThat(names(search("안반데기 왕산면", null, null))).containsExactly("강릉 안반데기");
		assertThat(search("안반데기 제주", null, null)).isEmpty();
	}

	@Test
	@DisplayName("지역으로 찾으면 이름에 든 명소가 앞선다")
	void nameMatchesFirst() {
		List<ObservationSpotResponse> spots = search("강릉", null, null);

		assertThat(spots).isNotEmpty();
		assertThat(spots.get(0).title()).contains("강릉");
		assertThat(spots).allSatisfy(spot -> assertThat(spot.title() + spot.address()).contains("강릉"));
	}

	@Test
	@DisplayName("종류를 고르지 않으면 열린 관측지만, 고르면 그 종류만 찾는다")
	void kind() {
		assertThat(search("천문대", null, null)).isNotEmpty()
			.allSatisfy(spot -> assertThat(spot.kind()).isEqualTo("OPEN_SITE"));
		assertThat(search("천문대", SpotKind.FACILITY, null)).isNotEmpty()
			.allSatisfy(spot -> assertThat(spot.kind()).isEqualTo("FACILITY"));
	}

	@Test
	@DisplayName("영문은 대소문자를 가리지 않고, 개수 한도를 지킨다")
	void caseAndLimit() {
		assertThat(search("강원", null, 3)).hasSize(3);
		assertThat(SearchObservationSpotsCommand.from(new SearchObservationSpotsRequest(" Gangwon  ABC ", null, null)))
			.isEqualTo(new SearchObservationSpotsCommand(List.of("gangwon", "abc"), SpotKind.OPEN_SITE, 20));
	}

	private List<ObservationSpotResponse> search(String query, SpotKind kind, Integer limit) {
		return observationSpotApplicationService.searchSpots(
			SearchObservationSpotsCommand.from(new SearchObservationSpotsRequest(query, kind, limit)));
	}

	private static List<String> names(List<ObservationSpotResponse> spots) {
		return spots.stream().map(ObservationSpotResponse::title).toList();
	}
}
