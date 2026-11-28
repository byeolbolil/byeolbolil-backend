package xyz.ncookie.stargazer.domain.gear.application.dto;

import xyz.ncookie.stargazer.domain.gear.domain.GearDomainService;
import xyz.ncookie.stargazer.domain.gear.dto.request.SaveGearSetRequest;

public record SaveGearSetCommand(Long memberId, String name, String body, String lens, String extras) {

	/** 앞뒤 공백을 떼고 빈 칸은 null로 둔다 */
	public static SaveGearSetCommand from(Long memberId, SaveGearSetRequest request) {
		return new SaveGearSetCommand(
			memberId,
			GearDomainService.clean(request.name()),
			GearDomainService.clean(request.body()),
			GearDomainService.clean(request.lens()),
			GearDomainService.clean(request.extras()));
	}
}
