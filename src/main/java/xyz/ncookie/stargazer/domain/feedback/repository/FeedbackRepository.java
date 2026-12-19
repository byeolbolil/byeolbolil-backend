package xyz.ncookie.stargazer.domain.feedback.repository;

import java.util.Collection;
import java.util.List;

import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Slice;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import xyz.ncookie.stargazer.domain.feedback.entity.Feedback;

public interface FeedbackRepository extends JpaRepository<Feedback, Long> {

	Slice<Feedback> findAllByOrderByCreatedAtDescIdDesc(Pageable pageable);

	List<Feedback> findAllByPlanIdIn(Collection<Long> planIds);

	boolean existsByPlanId(Long planId);

	@Modifying
	@Query("update Feedback f set f.planId = null where f.planId in :planIds")
	int detachPlans(@Param("planIds") Collection<Long> planIds);
}
