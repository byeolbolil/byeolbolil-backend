package xyz.ncookie.stargazer.domain.report.entity;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.EnumSet;
import java.util.Set;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ReportConditionsConverterTest {

	private final ReportConditionsConverter converter = new ReportConditionsConverter();

	@Test
	@DisplayName("고른 순서와 상관없이 선언 순서로 쉼표로 이어 담는다")
	void joinsInDeclarationOrder() {
		assertThat(converter.convertToDatabaseColumn(Set.of(ReportCondition.ICY_ROAD, ReportCondition.STREETLIGHTS)))
			.isEqualTo("STREETLIGHTS,ICY_ROAD");
	}

	@Test
	@DisplayName("고른 것이 없으면 빈 문자열이고, 빈 문자열은 빈 집합으로 읽는다")
	void empty() {
		assertThat(converter.convertToDatabaseColumn(Set.of())).isEmpty();
		assertThat(converter.convertToDatabaseColumn(null)).isEmpty();
		assertThat(converter.convertToEntityAttribute("")).isEmpty();
		assertThat(converter.convertToEntityAttribute(null)).isEmpty();
	}

	@Test
	@DisplayName("담은 값을 그대로 읽는다")
	void roundTrip() {
		Set<ReportCondition> all = EnumSet.allOf(ReportCondition.class);
		assertThat(converter.convertToEntityAttribute(converter.convertToDatabaseColumn(all))).isEqualTo(all);
	}
}
