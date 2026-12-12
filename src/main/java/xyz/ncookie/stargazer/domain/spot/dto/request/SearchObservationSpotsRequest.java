package xyz.ncookie.stargazer.domain.spot.dto.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import xyz.ncookie.stargazer.domain.spot.entity.SpotKind;

/**
 * 이름이나 지역으로 명소 찾기. 지금은 MCP 도구 search_spots만 쓴다.
 *
 * @param query 이름이나 주소의 일부. 띄어 쓴 낱말이 모두 이름이나 주소에 들어 있는 명소를 찾는다
 * @param kind  빠지면 OPEN_SITE
 * @param limit 1~20, 빠지면 20
 */
public record SearchObservationSpotsRequest(

	@NotBlank(message = "찾을 명소의 이름이나 지역을 보내야 합니다.")
	@Size(max = 50, message = "찾는 말은 50자 이하여야 합니다.")
	String query,

	SpotKind kind,

	@Min(value = 1, message = "찾는 개수는 1 이상이어야 합니다.")
	@Max(value = 20, message = "찾는 개수는 20 이하여야 합니다.")
	Integer limit
) {
}
