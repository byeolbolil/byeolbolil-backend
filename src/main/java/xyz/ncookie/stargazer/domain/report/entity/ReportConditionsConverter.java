package xyz.ncookie.stargazer.domain.report.entity;

import java.util.Arrays;
import java.util.EnumSet;
import java.util.Set;
import java.util.stream.Collectors;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

/**
 * 현장 사정을 한 컬럼에 쉼표로 이어 담는다. 넷뿐이고 사정 하나로 후기를 찾는 일이 없어서 따로 테이블을 두지 않는다.
 * 비어 있으면 빈 문자열이다.
 */
@Converter
public class ReportConditionsConverter implements AttributeConverter<Set<ReportCondition>, String> {

	private static final String SEPARATOR = ",";

	@Override
	public String convertToDatabaseColumn(Set<ReportCondition> conditions) {
		if (conditions == null || conditions.isEmpty()) {
			return "";
		}
		return EnumSet.copyOf(conditions).stream().map(Enum::name).collect(Collectors.joining(SEPARATOR));
	}

	@Override
	public Set<ReportCondition> convertToEntityAttribute(String column) {
		EnumSet<ReportCondition> conditions = EnumSet.noneOf(ReportCondition.class);
		if (column == null || column.isBlank()) {
			return conditions;
		}
		Arrays.stream(column.split(SEPARATOR))
			.map(String::trim)
			.filter(name -> !name.isEmpty())
			.map(ReportCondition::valueOf)
			.forEach(conditions::add);
		return conditions;
	}
}
