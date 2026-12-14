package xyz.ncookie.stargazer.domain.media.repository;

import java.time.Instant;
import java.util.Collection;
import java.util.List;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import xyz.ncookie.stargazer.domain.media.entity.MediaKind;
import xyz.ncookie.stargazer.domain.media.entity.MediaStatus;
import xyz.ncookie.stargazer.domain.media.entity.ReportMedia;

public interface ReportMediaRepository extends JpaRepository<ReportMedia, Long> {

	/** 후기 여럿에 붙은 완료된 것. 올린 순서대로 */
	@Query("select m from ReportMedia m where m.report.id in :reportIds and m.status = :status order by m.id")
	List<ReportMedia> findAllByReportIdsAndStatus(@Param("reportIds") Collection<Long> reportIds,
		@Param("status") MediaStatus status);

	/** 한 회원의 남에게 보이는 사진 수. 완료됐고 가려지지 않은 것, 종류는 입력으로 정한다 */
	@Query("select count(m) from ReportMedia m where m.member.id = :memberId and m.kind = :kind "
		+ "and m.status = :status and m.hidden = false")
	long countVisibleByMemberId(@Param("memberId") Long memberId, @Param("kind") MediaKind kind,
		@Param("status") MediaStatus status);

	List<ReportMedia> findAllByReport_Id(Long reportId);

	boolean existsByReport_IdAndHiddenTrue(Long reportId);

	List<ReportMedia> findAllByMember_Id(Long memberId);

	/** 한 후기에 붙었거나 붙는 중인 것의 수. 완료되지 않은 것도 자리를 차지한다 */
	long countByReport_Id(Long reportId);

	/** 그 열쇠의 사진 줄이 아직 있는지. 업로드 주소가 끝난 뒤 남은 파일을 지울지 정할 때 쓴다 */
	boolean existsByObjectKey(String objectKey);

	List<ReportMedia> findAllByStatusAndCreatedAtBefore(MediaStatus status, Instant before);

	/** 신고 하나를 더한다. 두 사람이 동시에 신고해도 수를 잃지 않게 DB에서 더한다 */
	@Modifying(clearAutomatically = true, flushAutomatically = true)
	@Query("update ReportMedia m set m.flagCount = m.flagCount + 1 where m.id = :mediaId")
	void incrementFlagCount(@Param("mediaId") Long mediaId);

	/** 쌓인 신고가 기준에 닿았으면 가린다. 가렸으면 1이다 */
	@Modifying(clearAutomatically = true, flushAutomatically = true)
	@Query("update ReportMedia m set m.hidden = true "
		+ "where m.id = :mediaId and m.hidden = false and m.flagCount >= :threshold")
	int hideIfFlagged(@Param("mediaId") Long mediaId, @Param("threshold") int threshold);

	/**
	 * 명소별 남에게 보이는 사진 수. [spotId, 수] 쌍이고 사진이 없는 명소는 나오지 않는다. 명소 후기의 것만 센다.
	 * 연결 해제된 회원이 올린 것은 세지 않는다.
	 */
	@Query("select r.spot.id, count(m) from ReportMedia m join m.report r where r.spot.id in :spotIds "
		+ "and m.kind = :kind and m.status = :status and m.hidden = false and m.member.unlinkedAt is null "
		+ "group by r.spot.id")
	List<Object[]> countVisibleBySpotIds(@Param("spotIds") Collection<Long> spotIds, @Param("kind") MediaKind kind,
		@Param("status") MediaStatus status);

	/**
	 * 명소마다 남에게 보이는 사진 가운데 다녀온 밤이 늦은 것부터 limit개의 [mediaId, spotId] 쌍. 같은 밤이면 나중에 올린 것이 먼저다.
	 * 명소별로 따로 묻지 않도록 윈도 함수로 한 번에 자른다(MySQL 8). 연결 해제된 회원이 올린 것은 빠진다.
	 */
	@Query(value = "select t.id, t.spot_id from ("
		+ "select m.id as id, r.spot_id as spot_id, row_number() over ("
		+ "partition by r.spot_id order by r.night_date desc, m.created_at desc, m.id desc) as rn "
		+ "from observation_report_photo m join observation_report r on r.id = m.report_id "
		+ "join member u on u.id = m.member_id and u.unlinked_at is null "
		+ "where r.spot_id in (:spotIds) and m.kind = 'PHOTO' and m.status = 'READY' and m.hidden = false) t "
		+ "where t.rn <= :limit order by t.spot_id, t.rn", nativeQuery = true)
	List<Object[]> findLatestVisibleIdsBySpotIds(@Param("spotIds") Collection<Long> spotIds,
		@Param("limit") int limit);

	/** 후기 여럿에 붙은 남에게 보이는 것. 후기와 올린 사람을 함께 읽는다. 순서는 정하지 않는다. 연결 해제된 회원이 올린 것은 빠진다 */
	@Query("select m from ReportMedia m join fetch m.report join fetch m.member u where m.report.id in :reportIds "
		+ "and m.kind = :kind and m.status = :status and m.hidden = false and u.unlinkedAt is null")
	List<ReportMedia> findVisibleWithReportAndMemberByReportIds(@Param("reportIds") Collection<Long> reportIds,
		@Param("kind") MediaKind kind, @Param("status") MediaStatus status);

	/** 후기와 올린 사람을 함께 읽는다. 순서는 정하지 않는다 */
	@Query("select m from ReportMedia m join fetch m.report join fetch m.member where m.id in :ids")
	List<ReportMedia> findAllWithReportAndMemberByIdIn(@Param("ids") Collection<Long> ids);

	/** 관리자가 볼 가려진 것. 늦게 올린 것부터, 후기와 명소와 작성자를 함께 읽는다 */
	@EntityGraph(attributePaths = {"report", "report.spot", "member"})
	@Query("select m from ReportMedia m where m.hidden = true order by m.id desc")
	List<ReportMedia> findAllHidden();
}
