package xyz.ncookie.stargazer.domain.gear.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;
import xyz.ncookie.stargazer.domain.gear.entity.GearSet;

@Schema(description = "저장해 둔 장비 묶음")
public record GearSetResponse(

	@Schema(description = "묶음 ID", example = "3")
	Long gearSetId,

	@Schema(description = "묶음 이름", example = "A7M4 + 14mm")
	String name,

	@Schema(description = "본체. 비었으면 null", example = "Sony A7M4")
	String body,

	@Schema(description = "렌즈. 비었으면 null", example = "14mm f/1.8")
	String lens,

	@Schema(description = "그 밖의 장비. 비었으면 null", example = "삼각대")
	String extras
) {

	public static GearSetResponse from(GearSet gearSet) {
		return new GearSetResponse(
			gearSet.getId(), gearSet.getName(), gearSet.getBody(), gearSet.getLens(), gearSet.getExtras());
	}
}
