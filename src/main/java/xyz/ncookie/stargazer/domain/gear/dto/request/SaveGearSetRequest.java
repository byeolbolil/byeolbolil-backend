package xyz.ncookie.stargazer.domain.gear.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import xyz.ncookie.stargazer.domain.gear.entity.GearSet;

@Schema(description = "장비 묶음. 칸마다 40자까지다")
public record SaveGearSetRequest(

	@Schema(description = "묶음 이름", example = "A7M4 + 14mm", requiredMode = Schema.RequiredMode.REQUIRED)
	@NotBlank
	@Size(max = GearSet.FIELD_MAX)
	String name,

	@Schema(description = "본체. 폰 기종이나 카메라", example = "Sony A7M4")
	@Size(max = GearSet.FIELD_MAX)
	String body,

	@Schema(description = "렌즈", example = "14mm f/1.8")
	@Size(max = GearSet.FIELD_MAX)
	String lens,

	@Schema(description = "그 밖의 장비. 삼각대, 적도의, 필터 같은 것", example = "삼각대")
	@Size(max = GearSet.FIELD_MAX)
	String extras
) {
}
