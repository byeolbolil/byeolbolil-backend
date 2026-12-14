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

	/** 알림을 켠 설정. 제공자에서 연결을 끊은 회원(연결 해제됨)은 빠진다 */
	List<AlertSetting> findAllByEnabledTrueAndMember_UnlinkedAtIsNull();

	@Modifying
	@Query("delete from AlertSetting s where s.member.id = :memberId")
	void deleteAllByMemberId(@Param("memberId") Long memberId);
}
