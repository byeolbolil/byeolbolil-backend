package xyz.ncookie.stargazer.domain.media.repository;

import java.util.Collection;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import xyz.ncookie.stargazer.domain.media.entity.ReportMediaFlag;

public interface ReportMediaFlagRepository extends JpaRepository<ReportMediaFlag, Long> {

	boolean existsByMedia_IdAndMember_Id(Long mediaId, Long memberId);

	/** 사진 여럿에 쌓인 신고. [mediaId, reason, count] */
	@Query("select f.media.id, f.reason, count(f) from ReportMediaFlag f where f.media.id in :mediaIds "
		+ "group by f.media.id, f.reason")
	List<Object[]> countByReason(@Param("mediaIds") Collection<Long> mediaIds);

	@Modifying(clearAutomatically = true, flushAutomatically = true)
	@Query("delete from ReportMediaFlag f where f.media.id in :mediaIds")
	void deleteAllByMediaIds(@Param("mediaIds") Collection<Long> mediaIds);

	@Modifying(clearAutomatically = true, flushAutomatically = true)
	@Query("delete from ReportMediaFlag f where f.member.id = :memberId")
	void deleteAllByMemberId(@Param("memberId") Long memberId);
}
