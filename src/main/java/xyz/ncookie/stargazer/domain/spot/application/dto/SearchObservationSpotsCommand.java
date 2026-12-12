package xyz.ncookie.stargazer.domain.spot.application.dto;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;

import xyz.ncookie.stargazer.domain.spot.dto.request.SearchObservationSpotsRequest;
import xyz.ncookie.stargazer.domain.spot.entity.SpotKind;

/**
 * @param words 찾는 말을 띄어쓰기로 나눈 낱말. 소문자다
 */
public record SearchObservationSpotsCommand(List<String> words, SpotKind kind, int limit) {

	public static final int MAX_LIMIT = 20;

	public static SearchObservationSpotsCommand from(SearchObservationSpotsRequest request) {
		List<String> words = Arrays.stream(request.query().trim().split("\\s+"))
			.map(word -> word.toLowerCase(Locale.ROOT))
			.toList();
		return new SearchObservationSpotsCommand(
			words,
			request.kind() != null ? request.kind() : SpotKind.OPEN_SITE,
			request.limit() != null ? request.limit() : MAX_LIMIT
		);
	}
}
