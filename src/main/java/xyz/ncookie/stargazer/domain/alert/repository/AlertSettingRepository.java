package xyz.ncookie.stargazer.domain.alert.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import xyz.ncookie.stargazer.domain.alert.entity.AlertSetting;

public interface AlertSettingRepository extends JpaRepository<AlertSetting, Long> {

	Optional<AlertSetting> findByMember_Id(Long memberId);

	List<AlertSetting> findAllByEnabledTrue();

	@Modifying
	@Query("delete from AlertSetting s where s.member.id = :memberId")
	void deleteAllByMemberId(@Param("memberId") Long memberId);
}
