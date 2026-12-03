package xyz.ncookie.stargazer.domain.spot.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import xyz.ncookie.stargazer.domain.spot.entity.ObservationSpot;

public interface ObservationRepository extends JpaRepository<ObservationSpot, Long> {

	// 특정 좌표(centerLon, centerLat)로부터 radius(미터 단위) 이내의 명소를 찾음
	@Query(value = "SELECT * FROM observation_spot s " +
		"WHERE ST_Distance_Sphere(POINT(s.longitude, s.latitude), POINT(:centerLon, :centerLat)) <= :radius " +
		"AND (s.status IS NULL OR s.status = 'ACTIVE') " +
		"ORDER BY ST_Distance_Sphere(POINT(s.longitude, s.latitude), POINT(:centerLon, :centerLat))",
		nativeQuery = true)
	List<ObservationSpot> findSpotsWithinRadius(@Param("centerLat") double centerLat,
		@Param("centerLon") double centerLon,
		@Param("radius") double radiusInMeters);

	/** 후기를 받는 명소(보여 주는 열린 관측지)의 [id, title, latitude, longitude]. 컬렉션은 읽지 않는다 */
	@Query("select s.id, s.title, s.latitude, s.longitude from ObservationSpot s "
		+ "where (s.status is null or s.status = xyz.ncookie.stargazer.domain.spot.entity.SpotStatus.ACTIVE) "
		+ "and (s.kind is null or s.kind = xyz.ncookie.stargazer.domain.spot.entity.SpotKind.OPEN_SITE)")
	List<Object[]> findReportableCoordinates();

	/** 후기를 받는 명소의 서는 자리 가운데 좌표를 아는 것의 [spotId, latitude, longitude] */
	@Query("select s.id, p.latitude, p.longitude from ObservationSpot s join s.points p "
		+ "where (s.status is null or s.status = xyz.ncookie.stargazer.domain.spot.entity.SpotStatus.ACTIVE) "
		+ "and (s.kind is null or s.kind = xyz.ncookie.stargazer.domain.spot.entity.SpotKind.OPEN_SITE) "
		+ "and p.latitude is not null and p.longitude is not null")
	List<Object[]> findReportablePointCoordinates();
}
