package xyz.ncookie.stargazer.domain.recommend.domain;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;

import org.springframework.stereotype.Service;

import lombok.RequiredArgsConstructor;
import xyz.ncookie.stargazer.domain.recommend.entity.NightArchive;
import xyz.ncookie.stargazer.domain.recommend.model.NightAssessment;
import xyz.ncookie.stargazer.domain.recommend.repository.NightArchiveRepository;
import xyz.ncookie.stargazer.domain.spot.entity.ObservationSpot;
import xyz.ncookie.stargazer.domain.weather.model.ForecastSource;

/**
 * 밤 평가 기록. 명소 하나의 한 밤에 한 줄만 두고, 같은 밤을 다시 적으면 덮어쓴다.
 */
@Service
@RequiredArgsConstructor
public class NightArchiveDomainService {

	private final NightArchiveRepository nightArchiveRepository;
	private final Clock clock;

	/** 그 명소의 그 밤 줄이 있으면 덮어쓰고, 없으면 새로 만든다 */
	public NightArchive record(
		ObservationSpot spot, LocalDate nightDate, NightAssessment night,
		ForecastSource source, Instant issuedAt, boolean closed
	) {
		NightArchive archive = nightArchiveRepository.findBySpot_IdAndNightDate(spot.getId(), nightDate)
			.orElseGet(() -> new NightArchive(spot, nightDate));
		archive.record(night, source, issuedAt, closed, clock.instant());
		return nightArchiveRepository.save(archive);
	}
}
