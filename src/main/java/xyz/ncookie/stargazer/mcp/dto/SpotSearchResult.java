package xyz.ncookie.stargazer.mcp.dto;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * search_spots의 결과. 별볼일이 골라 둔 명소만 찾는다.
 */
public record SpotSearchResult(String query, String kind, List<Spot> spots) {

	@JsonInclude(JsonInclude.Include.NON_NULL)
	public record Spot(
		long spotId,
		String name,
		String address,
		String kind,
		@JsonInclude(JsonInclude.Include.NON_EMPTY)
		List<String> tags,
		String description,
		String url
	) {}
}
