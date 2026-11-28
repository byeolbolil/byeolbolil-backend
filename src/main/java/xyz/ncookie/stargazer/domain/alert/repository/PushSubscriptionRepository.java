package xyz.ncookie.stargazer.domain.alert.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import xyz.ncookie.stargazer.domain.alert.entity.PushSubscription;

public interface PushSubscriptionRepository extends JpaRepository<PushSubscription, Long> {

	Optional<PushSubscription> findByEndpoint(String endpoint);

	List<PushSubscription> findAllByMember_Id(Long memberId);

	@Modifying
	@Query("delete from PushSubscription s where s.member.id = :memberId")
	void deleteAllByMemberId(@Param("memberId") Long memberId);
}
