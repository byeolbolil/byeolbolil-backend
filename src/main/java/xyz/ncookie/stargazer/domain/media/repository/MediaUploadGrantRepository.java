package xyz.ncookie.stargazer.domain.media.repository;

import java.time.Instant;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import xyz.ncookie.stargazer.domain.media.entity.MediaKind;
import xyz.ncookie.stargazer.domain.media.entity.MediaUploadGrant;

public interface MediaUploadGrantRepository extends JpaRepository<MediaUploadGrant, Long> {

	/** 한 사람이 그 시각 뒤로 받은 업로드 주소의 수. 지운 사진의 것도 든다 */
	long countByMemberIdAndKindAndIssuedAtGreaterThanEqual(Long memberId, MediaKind kind, Instant since);

	/** 주소가 끝났는데 아직 남은 파일을 확인하지 않은 것 */
	List<MediaUploadGrant> findAllBySweptFalseAndExpiresAtBefore(Instant now);

	@Modifying(clearAutomatically = true, flushAutomatically = true)
	@Query("delete from MediaUploadGrant g where g.issuedAt < :before")
	int deleteAllIssuedBefore(@Param("before") Instant before);
}
