package xyz.ncookie.stargazer.domain.usage.entity;

import java.time.LocalDate;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 하루 동안 센 수. 사람을 가리킬 값(IP, 회원, 브라우저)은 두지 않고 날짜, 종류, 이름별 합계만 둔다.
 * 쓰기는 UsageDailyRepository의 upsert 한 문장뿐이다(docs/decisions.md 2026-12-13 "MCP로 들어온 방문과 도구 호출 세기").
 */
@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Table(name = "usage_daily",
	uniqueConstraints = @UniqueConstraint(name = "uk_usage_daily", columnNames = {"usage_date", "kind", "name"}))
public class UsageDaily {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	/** 한국 시간의 날짜 */
	@Column(name = "usage_date", nullable = false)
	private LocalDate usageDate;

	/**
	 * UsageKind의 이름. enum으로 매핑하면 Hibernate가 enum 열이나 CHECK 제약을 만들고, 종류를 더할 때 ddl-auto: update가 그걸
	 * 고치지 않는다. 그래서 글자 열로 두고 값은 UsageKind로만 쓴다.
	 */
	@Column(nullable = false, length = 20)
	private String kind;

	@Column(nullable = false, length = 60)
	private String name;

	@Column(nullable = false)
	private long count;
}
