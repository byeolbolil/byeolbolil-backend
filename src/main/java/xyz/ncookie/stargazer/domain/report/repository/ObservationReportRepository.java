package xyz.ncookie.stargazer.domain.report.repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import xyz.ncookie.stargazer.domain.report.entity.ObservationReport;

public interface ObservationReportRepository extends JpaRepository<ObservationReport, Long> {

	Optional<ObservationReport> findByMember_IdAndSpot_IdAndNightDate(Long memberId, Long spotId, LocalDate nightDate);

	/** 한 명소의 최근 후기. 늦은 밤부터, 같은 밤이면 나중에 고친 것부터. 닉네임을 함께 읽는다 */
	@EntityGraph(attributePaths = "member")
	@Query("select r from ObservationReport r where r.spot.id = :spotId "
		+ "order by r.nightDate desc, r.updatedAt desc, r.id desc")
	List<ObservationReport> findRecentBySpotId(@Param("spotId") Long spotId, Pageable pageable);

	@EntityGraph(attributePaths = "member")
	List<ObservationReport> findAllByMember_IdAndSpot_IdOrderByNightDateDesc(Long memberId, Long spotId);

	/** 고른 것별 개수. [outcome, count] 쌍이다 */
	@Query("select r.outcome, count(r) from ObservationReport r where r.spot.id = :spotId group by r.outcome")
	List<Object[]> countByOutcome(@Param("spotId") Long spotId);

	@Modifying(clearAutomatically = true, flushAutomatically = true)
	@Query("delete from ObservationReport r where r.member.id = :memberId")
	void deleteAllByMemberId(@Param("memberId") Long memberId);
}
