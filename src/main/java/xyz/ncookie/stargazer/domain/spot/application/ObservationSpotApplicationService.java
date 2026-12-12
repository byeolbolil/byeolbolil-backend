package xyz.ncookie.stargazer.domain.spot.application;

import java.util.Comparator;
import java.util.List;
import java.util.Locale;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import xyz.ncookie.stargazer.domain.spot.application.dto.SearchObservationSpotsCommand;
import xyz.ncookie.stargazer.domain.spot.domain.ObservationSpotDomainService;
import xyz.ncookie.stargazer.domain.spot.dto.request.ObservationSpotRequest;
import xyz.ncookie.stargazer.domain.spot.dto.response.ObservationSpotResponse;
import xyz.ncookie.stargazer.domain.spot.entity.ObservationSpot;
import xyz.ncookie.stargazer.domain.spot.entity.SpotKind;
import xyz.ncookie.stargazer.domain.spot.repository.ObservationRepository;

@Service
@Slf4j
@RequiredArgsConstructor
public class ObservationSpotApplicationService {

	private final ObservationSpotDomainService observationSpotDomainService;
	private final ObservationRepository observationRepository;

	@Transactional(readOnly = true)
	public List<ObservationSpotResponse> getObservationSpots(ObservationSpotRequest request) {

		if (request.lat() != null && request.lon() != null) {
			double radiusKm = (request.radius() != null) ? request.radius() : 20.0;
			double radiusMeters = radiusKm * 1000;

			return observationRepository.findSpotsWithinRadius(request.lat(), request.lon(), radiusMeters)
				.stream()
				.filter(spot -> matchesKind(spot, request.kind()))
				.map(ObservationSpotResponse::from)
				.toList();
		}

		return observationRepository.findAll()
			.stream()
			.filter(ObservationSpot::isActive)
			.filter(spot -> matchesKind(spot, request.kind()))
			.map(ObservationSpotResponse::from)
			.toList();
	}

	/**
	 * 이름이나 지역으로 명소를 찾는다. 낱말이 모두 이름이나 주소에 들어 있는 명소이고, 낱말이 모두 이름에 든 명소가 앞선다.
	 * 명소는 백여 곳이라 목록을 메모리에서 거른다. 지명 검색(geocode)은 쓰지 않는다. 카카오 로컬의 결과는 다시 내보낼 수 없다.
	 */
	@Transactional(readOnly = true)
	public List<ObservationSpotResponse> searchSpots(SearchObservationSpotsCommand command) {
		return observationRepository.findAll()
			.stream()
			.filter(ObservationSpot::isActive)
			.filter(spot -> spot.getKind() == command.kind())
			.filter(spot -> command.words().stream().allMatch(word -> contains(spot.getTitle(), word)
				|| contains(spot.getAddress(), word)))
			.sorted(Comparator
				.comparing((ObservationSpot spot) -> !command.words().stream()
					.allMatch(word -> contains(spot.getTitle(), word)))
				.thenComparing(ObservationSpot::getId))
			.limit(command.limit())
			.map(ObservationSpotResponse::from)
			.toList();
	}

	private static boolean contains(String text, String word) {
		return text != null && text.toLowerCase(Locale.ROOT).contains(word);
	}

	private static boolean matchesKind(ObservationSpot spot, SpotKind kind) {
		return kind == null || spot.getKind() == kind;
	}
}
