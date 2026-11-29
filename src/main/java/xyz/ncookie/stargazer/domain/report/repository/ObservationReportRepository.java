package xyz.ncookie.stargazer.domain.report.repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import java.util.Collection;

import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Slice;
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

	/** 한 회원의 후기 한 쪽. 늦은 밤부터, 같은 밤이면 나중에 고친 것부터. 명소와 닉네임을 함께 읽는다 */
	@EntityGraph(attributePaths = {"member", "spot"})
	@Query("select r from ObservationReport r where r.member.id = :memberId "
		+ "order by r.nightDate desc, r.updatedAt desc, r.id desc")
	Slice<ObservationReport> findSliceByMemberId(@Param("memberId") Long memberId, Pageable pageable);

	/** 회원별 다녀온 밤의 수. [memberId, 밤의 수] 쌍이다. 후기가 없는 회원은 나오지 않는다 */
	@Query("select r.member.id, count(distinct r.nightDate) from ObservationReport r "
		+ "where r.member.id in :memberIds group by r.member.id")
	List<Object[]> countNightsByMemberIds(@Param("memberIds") Collection<Long> memberIds);

	/** 고른 것별 개수. [outcome, count] 쌍이다 */
	@Query("select r.outcome, count(r) from ObservationReport r where r.spot.id = :spotId group by r.outcome")
	List<Object[]> countByOutcome(@Param("spotId") Long spotId);

	@Modifying(clearAutomatically = true, flushAutomatically = true)
	@Query("delete from ObservationReport r where r.member.id = :memberId")
	void deleteAllByMemberId(@Param("memberId") Long memberId);
}
