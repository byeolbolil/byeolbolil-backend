package xyz.ncookie.stargazer.domain.plan.repository;

import java.time.LocalDate;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import xyz.ncookie.stargazer.domain.plan.entity.NightPlan;
import xyz.ncookie.stargazer.domain.plan.entity.PlanStatus;

public interface NightPlanRepository extends JpaRepository<NightPlan, Long> {

	List<NightPlan> findAllByMember_IdAndStatusAndNightDateBetweenOrderByNightDateAsc(
		Long memberId, PlanStatus status, LocalDate from, LocalDate to);

	boolean existsByMember_IdAndStatusAndNightDateAndIdNot(Long memberId, PlanStatus status, LocalDate nightDate,
		Long id);

	boolean existsByMember_IdAndStatusAndNightDate(Long memberId, PlanStatus status, LocalDate nightDate);

	/** 연결을 끊은 회원의 계획은 알리지 않는다. 좋은 밤 알림과 같다 */
	@Query("select p from NightPlan p join fetch p.member m where p.status = :status "
		+ "and p.nightDate between :from and :to and m.unlinkedAt is null order by p.id")
	List<NightPlan> findAllToWatch(@Param("status") PlanStatus status, @Param("from") LocalDate from,
		@Param("to") LocalDate to);

	@Query("select p from NightPlan p where p.nightDate < :before and p.originLatitude is not null")
	List<NightPlan> findAllWithOriginBefore(@Param("before") LocalDate before);

	@Query("select p.id from NightPlan p where p.member.id = :memberId")
	List<Long> findIdsByMemberId(@Param("memberId") Long memberId);

	@Modifying
	@Query("delete from NightPlan p where p.member.id = :memberId")
	void deleteAllByMemberId(@Param("memberId") Long memberId);
}
