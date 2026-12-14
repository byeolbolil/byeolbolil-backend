package xyz.ncookie.stargazer.domain.member.repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import jakarta.persistence.LockModeType;
import xyz.ncookie.stargazer.domain.member.entity.Member;
import xyz.ncookie.stargazer.domain.member.entity.AuthProvider;

@Repository
public interface MemberRepository extends JpaRepository<Member, Long> {

	Optional<Member> findByEmailAndAuthProvider(String email, AuthProvider authProvider);

	Optional<Member> findByAuthProviderAndProviderId(AuthProvider authProvider, String providerId);

	boolean existsByEmailAndAuthProvider(String email, AuthProvider authProvider);

	List<Member> findAllByEmail(String email);

	// 비교는 컬럼의 콜레이션(운영과 테스트 모두 utf8mb4_unicode_ci)을 따라 대소문자를 가리지 않는다
	boolean existsByNickname(String nickname);

	boolean existsByNicknameAndIdNot(String nickname, Long id);

	/** 그 시각이나 그 전에 연결 해제됨으로 표시한 회원의 id */
	@Query("select m.id from Member m where m.unlinkedAt <= :cutoff order by m.id")
	List<Long> findIdsUnlinkedAtOrBefore(@Param("cutoff") Instant cutoff);

	/** 회원 줄을 쓰기 잠금으로 읽는다(SELECT ... FOR UPDATE). 트랜잭션이 끝날 때까지 같은 회원의 다른 잠금이 기다린다 */
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select m from Member m where m.id = :id")
	Optional<Member> findByIdForUpdate(@Param("id") Long id);
}
