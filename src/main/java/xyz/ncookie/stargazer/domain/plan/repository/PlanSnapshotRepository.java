package xyz.ncookie.stargazer.domain.plan.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import xyz.ncookie.stargazer.domain.plan.entity.PlanSnapshot;

public interface PlanSnapshotRepository extends JpaRepository<PlanSnapshot, Long> {

	Optional<PlanSnapshot> findFirstByPlan_IdOrderByTakenAtDescIdDesc(Long planId);

	List<PlanSnapshot> findAllByPlan_IdOrderByIdAsc(Long planId);

	@Modifying
	@Query("delete from PlanSnapshot s where s.plan.id in (select p.id from NightPlan p where p.member.id = :memberId)")
	void deleteAllByMemberId(@Param("memberId") Long memberId);
}
