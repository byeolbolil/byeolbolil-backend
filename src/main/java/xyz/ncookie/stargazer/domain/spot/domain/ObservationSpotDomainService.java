package xyz.ncookie.stargazer.domain.spot.domain;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import xyz.ncookie.stargazer.domain.spot.entity.ObservationSpot;
import xyz.ncookie.stargazer.domain.spot.exception.ObservationSpotErrorCode;
import xyz.ncookie.stargazer.domain.spot.exception.ObservationSpotException;
import xyz.ncookie.stargazer.domain.spot.repository.ObservationRepository;

@Service
@Slf4j
@RequiredArgsConstructor
public class ObservationSpotDomainService {

	private final ObservationRepository observationRepository;

	public List<ObservationSpot> findAll() {
		return observationRepository.findAll();
	}

	/** 밤 추천의 후보. 지금 보여 주는 열린 관측지만이다. 천문대 같은 체험 시설과 뺀 곳은 들어가지 않는다 */
	public List<ObservationSpot> findRecommendable() {
		return observationRepository.findAll().stream()
			.filter(ObservationSpot::isRecommendable)
			.toList();
	}

	/**
	 * 후기를 받는 명소들의 자리. 후기를 받는 곳(isRecommendable)만이라 뺀 곳과 체험 시설은 없다.
	 * 명소 수와 상관없이 쿼리 둘이고, 링크나 영상 같은 컬렉션은 읽지 않는다.
	 */
	public List<ReportablePlace> findReportablePlaces() {
		Map<Long, List<ReportablePlace.Position>> points = new HashMap<>();
		for (Object[] row : observationRepository.findReportablePointCoordinates()) {
			points.computeIfAbsent((Long) row[0], id -> new ArrayList<>())
				.add(new ReportablePlace.Position((Double) row[1], (Double) row[2]));
		}
		return observationRepository.findReportableCoordinates().stream()
			.map(row -> new ReportablePlace((Long) row[0], (String) row[1], (Double) row[2], (Double) row[3],
				List.copyOf(points.getOrDefault((Long) row[0], List.of()))))
			.toList();
	}

	public ObservationSpot findById(Long spotId) {

		return observationRepository.findById(spotId)
			.orElseThrow(() -> new ObservationSpotException(ObservationSpotErrorCode.SPOT_NOT_FOUND, spotId.toString()));
	}

	/** 지금 보여 주는 명소. 목록에서 뺀(RETIRED) 명소는 없는 명소와 같게 404로 알린다 */
	public ObservationSpot findActiveById(Long spotId) {
		ObservationSpot spot = findById(spotId);
		if (!spot.isActive()) {
			throw new ObservationSpotException(ObservationSpotErrorCode.SPOT_NOT_FOUND, spotId.toString());
		}
		return spot;
	}
}
