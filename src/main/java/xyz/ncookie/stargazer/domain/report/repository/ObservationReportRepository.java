package xyz.ncookie.stargazer.domain.report.repository;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import java.util.Collection;

import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Slice;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import xyz.ncookie.stargazer.domain.report.entity.ObservationReport;

public interface ObservationReportRepository extends JpaRepository<ObservationReport, Long> {

	Optional<ObservationReport> findByMember_IdAndSpot_IdAndNightDate(Long memberId, Long spotId, LocalDate nightDate);

	/** 한 명소의 최근 후기. 늦은 밤부터, 같은 밤이면 나중에 고친 것부터. 닉네임을 함께 읽는다. 연결 해제된 회원의 후기는 빠진다 */
	@EntityGraph(attributePaths = "member")
	@Query("select r from ObservationReport r where r.spot.id = :spotId and r.member.unlinkedAt is null "
		+ "order by r.nightDate desc, r.updatedAt desc, r.id desc")
	List<ObservationReport> findRecentBySpotId(@Param("spotId") Long spotId, Pageable pageable);

	@EntityGraph(attributePaths = "member")
	List<ObservationReport> findAllByMember_IdAndSpot_IdOrderByNightDateDesc(Long memberId, Long spotId);

	/** 한 회원의 후기 한 쪽. 늦은 밤부터, 같은 밤이면 나중에 고친 것부터. 명소와 닉네임을 함께 읽는다 */
	@EntityGraph(attributePaths = {"member", "spot"})
	@Query("select r from ObservationReport r where r.member.id = :memberId "
		+ "order by r.nightDate desc, r.updatedAt desc, r.id desc")
	Slice<ObservationReport> findSliceByMemberId(@Param("memberId") Long memberId, Pageable pageable);

	/** 회원별 다녀온 밤의 수. [memberId, 밤의 수] 쌍이다. 후기가 없는 회원은 나오지 않는다 */
	@Query("select r.member.id, count(distinct r.nightDate) from ObservationReport r "
		+ "where r.member.id in :memberIds group by r.member.id")
	List<Object[]> countNightsByMemberIds(@Param("memberIds") Collection<Long> memberIds);

	/** 고른 것별 개수. [outcome, count] 쌍이다. 연결 해제된 회원의 후기는 세지 않는다 */
	@Query("select r.outcome, count(r) from ObservationReport r where r.spot.id = :spotId "
		+ "and r.member.unlinkedAt is null group by r.outcome")
	List<Object[]> countByOutcome(@Param("spotId") Long spotId);

	/** 후기 여럿의 고른 것별 개수. [outcome, count] 쌍이다. 연결 해제된 회원의 후기는 세지 않는다 */
	@Query("select r.outcome, count(r) from ObservationReport r where r.id in :ids "
		+ "and r.member.unlinkedAt is null group by r.outcome")
	List<Object[]> countByOutcomeIdIn(@Param("ids") Collection<Long> ids);

	/** 한 명소의 후기와 그 명소에 셈하는 좌표 후기를 함께, 늦은 밤부터. 닉네임을 함께 읽는다. 연결 해제된 회원의 후기는 빠진다 */
	@EntityGraph(attributePaths = "member")
	@Query("select r from ObservationReport r where (r.spot.id = :spotId or r.id in :ids) "
		+ "and r.member.unlinkedAt is null "
		+ "order by r.nightDate desc, r.updatedAt desc, r.id desc")
	List<ObservationReport> findRecentBySpotIdOrIdIn(@Param("spotId") Long spotId, @Param("ids") Collection<Long> ids,
		Pageable pageable);

	/**
	 * 정확한 자리를 남에게 보이는 좌표 후기 가운데 자리들([위도, 경도]의 JSON 배열) 둘레의 사각형에 드는 것의
	 * [id, latitude, longitude]. 명소 바로 옆의 후기를 좁혀 찾는 데 쓴다(AdjacentSpots).
	 * 자리마다 shown_* 색인을 범위로 읽으므로 자리 수와 사각형에 실제로 드는 후기 수만큼 일하고, 후기 전체를 훑지 않는다.
	 * 보이는 좌표 후기는 shown_*이 정확한 자리와 같아 그 색인을 쓸 수 있다. 연결 해제된 회원의 후기는 빠진다.
	 */
	@Query(value = "SELECT DISTINCT r.id, r.latitude, r.longitude "
		+ "FROM JSON_TABLE(CAST(:anchors AS JSON), '$[*]' COLUMNS (lat DOUBLE PATH '$[0]', lon DOUBLE PATH '$[1]')) a "
		+ "JOIN observation_report r "
		+ "ON r.shown_latitude BETWEEN a.lat - :latSpan AND a.lat + :latSpan "
		+ "AND r.shown_longitude BETWEEN a.lon - :lonSpan AND a.lon + :lonSpan "
		+ "JOIN member m ON m.id = r.member_id AND m.unlinked_at IS NULL "
		+ "WHERE r.spot_id IS NULL AND r.location_public = TRUE AND r.location_withheld = FALSE",
		nativeQuery = true)
	List<Object[]> findShownCoordinateReportsAround(@Param("anchors") String anchors,
		@Param("latSpan") double latSpan, @Param("lonSpan") double lonSpan);

	/** 그 사람이 그 밤에 남긴 좌표 후기들. 같은 자리의 후기인지 가리는 데 쓴다 */
	List<ObservationReport> findAllByMember_IdAndSpotIsNullAndNightDate(Long memberId, LocalDate nightDate);

	/** 그 사람이 그 시각 뒤에 새로 남긴 좌표 후기의 수. 하루 상한을 센다 */
	long countByMember_IdAndSpotIsNullAndCreatedAtGreaterThanEqual(Long memberId, Instant since);

	/** 후기를 닉네임, 명소와 함께 읽는다. 순서는 정하지 않는다 */
	@EntityGraph(attributePaths = {"member", "spot"})
	@Query("select r from ObservationReport r where r.id in :ids")
	List<ObservationReport> findAllWithPlaceByIdIn(@Param("ids") List<Long> ids);

	@EntityGraph(attributePaths = {"member", "spot"})
	@Query("select r from ObservationReport r where r.id = :id")
	Optional<ObservationReport> findWithPlaceById(@Param("id") Long id);

	/**
	 * 남에게 보이는 자리(shown_*)가 중심에서 반경 안에 드는 후기의 id. 늦은 밤부터, 같은 밤이면 나중에 고친 것부터다.
	 * 위경도의 사각형으로 먼저 좁혀 인덱스를 타게 하고, 그 안에서 구면 거리로 거른다. excludeSpotId의 명소 후기와
	 * excludeIds의 후기(그 명소에 셈하는 좌표 후기)는 뺀다. excludeIds가 비면 SQL의 IN이 깨지므로 없는 id 하나를 넣어 보낸다.
	 * 연결 해제된 회원의 후기도 뺀다.
	 */
	@Query(value = "SELECT r.id FROM observation_report r "
		+ "JOIN member m ON m.id = r.member_id AND m.unlinked_at IS NULL "
		+ "WHERE r.shown_latitude BETWEEN :minLat AND :maxLat "
		+ "AND r.shown_longitude BETWEEN :minLon AND :maxLon "
		+ "AND ST_Distance_Sphere(POINT(r.shown_longitude, r.shown_latitude), POINT(:lon, :lat)) <= :radiusMeters "
		+ "AND (:excludeSpotId IS NULL OR r.spot_id IS NULL OR r.spot_id <> :excludeSpotId) "
		+ "AND r.id NOT IN (:excludeIds) "
		+ "ORDER BY r.night_date DESC, r.updated_at DESC, r.id DESC "
		+ "LIMIT :limit OFFSET :offset", nativeQuery = true)
	List<Long> findNearbyIds(@Param("lat") double lat, @Param("lon") double lon,
		@Param("minLat") double minLat, @Param("maxLat") double maxLat,
		@Param("minLon") double minLon, @Param("maxLon") double maxLon,
		@Param("radiusMeters") double radiusMeters, @Param("excludeSpotId") Long excludeSpotId,
		@Param("excludeIds") Collection<Long> excludeIds,
		@Param("limit") int limit, @Param("offset") long offset);

	/** 전국의 후기. 올라온 순서의 반대로. 연결 해제된 회원의 후기는 빠진다 */
	@Query("select r.id from ObservationReport r where r.member.unlinkedAt is null order by r.createdAt desc, r.id desc")
	Slice<Long> findRecentIds(Pageable pageable);

	/**
	 * 정확한 자리가 보이는 후기의 수. 명소 후기는 명소마다, 위치를 공개한 좌표 후기는 좌표마다 묶는다.
	 * 신고로 위치를 거둔 후기는 공개했어도 빠진다. 연결 해제된 회원의 후기도 빠진다.
	 * [spotId, spotTitle, shownLatitude, shownLongitude, count]이고 좌표 후기는 앞의 둘이 null이다.
	 */
	@Query("select s.id, s.title, r.shownLatitude, r.shownLongitude, count(r) from ObservationReport r "
		+ "left join r.spot s where (s.id is not null or (r.locationPublic = true and r.locationWithheld = false)) "
		+ "and r.member.unlinkedAt is null "
		+ "group by s.id, s.title, r.shownLatitude, r.shownLongitude")
	List<Object[]> countShownPoints();

	/**
	 * 위치를 공개하지 않았거나 신고로 위치를 거둔 좌표 후기의 수. 지역 이름과 칸마다 묶는다.
	 * [areaName, shownLatitude, shownLongitude, count]다. 연결 해제된 회원의 후기는 빠진다.
	 */
	@Query("select r.areaName, r.shownLatitude, r.shownLongitude, count(r) from ObservationReport r "
		+ "where r.spot is null and (r.locationPublic = false or r.locationWithheld = true) "
		+ "and r.member.unlinkedAt is null "
		+ "group by r.areaName, r.shownLatitude, r.shownLongitude")
	List<Object[]> countHiddenCells();

	@Modifying(clearAutomatically = true, flushAutomatically = true)
	@Query("delete from ObservationReport r where r.member.id = :memberId")
	void deleteAllByMemberId(@Param("memberId") Long memberId);
}
