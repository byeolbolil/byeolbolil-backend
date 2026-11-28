package xyz.ncookie.stargazer.domain.recommend.repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import xyz.ncookie.stargazer.domain.recommend.entity.NightArchive;

public interface NightArchiveRepository extends JpaRepository<NightArchive, Long> {

	Optional<NightArchive> findBySpot_IdAndNightDate(Long spotId, LocalDate nightDate);

	List<NightArchive> findAllByNightDate(LocalDate nightDate);
}
