package xyz.ncookie.stargazer.domain.usage.repository;

import java.time.LocalDate;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import xyz.ncookie.stargazer.domain.usage.entity.UsageDaily;

public interface UsageDailyRepository extends JpaRepository<UsageDaily, Long> {

	/**
	 * 그날 그 이름의 수를 하나 올린다. 줄이 없으면 1로 만든다. 읽고 고쳐 쓰지 않는 한 문장이라 동시에 불려도 수가 빠지지 않는다.
	 * 자기 트랜잭션에서 돌아서, 실패해도 부른 쪽의 트랜잭션을 망치지 않는다.
	 */
	@Transactional
	@Modifying
	@Query(value = "INSERT INTO usage_daily (usage_date, kind, name, count) VALUES (:date, :kind, :name, 1) "
		+ "ON DUPLICATE KEY UPDATE count = count + 1", nativeQuery = true)
	int increment(@Param("date") LocalDate date, @Param("kind") String kind, @Param("name") String name);

	List<UsageDaily> findByUsageDateBetweenOrderByUsageDateAscKindAscNameAsc(LocalDate from, LocalDate to);
}
