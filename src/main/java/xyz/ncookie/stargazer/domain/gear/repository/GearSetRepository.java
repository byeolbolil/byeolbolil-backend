package xyz.ncookie.stargazer.domain.gear.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import xyz.ncookie.stargazer.domain.gear.entity.GearSet;

public interface GearSetRepository extends JpaRepository<GearSet, Long> {

	List<GearSet> findAllByMember_IdOrderByIdAsc(Long memberId);

	long countByMember_Id(Long memberId);

	@Modifying(clearAutomatically = true, flushAutomatically = true)
	@Query("delete from GearSet g where g.member.id = :memberId")
	void deleteAllByMemberId(@Param("memberId") Long memberId);
}
