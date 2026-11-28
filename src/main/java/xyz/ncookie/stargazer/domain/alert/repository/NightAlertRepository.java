package xyz.ncookie.stargazer.domain.alert.repository;

import java.time.LocalDate;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import xyz.ncookie.stargazer.domain.alert.entity.NightAlert;

public interface NightAlertRepository extends JpaRepository<NightAlert, Long> {

	List<NightAlert> findAllByMember_IdAndNightDateBetween(Long memberId, LocalDate from, LocalDate to);

	@Modifying
	@Query("delete from NightAlert a where a.member.id = :memberId")
	void deleteAllByMemberId(@Param("memberId") Long memberId);
}
