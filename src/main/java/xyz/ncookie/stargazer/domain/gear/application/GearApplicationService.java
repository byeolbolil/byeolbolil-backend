package xyz.ncookie.stargazer.domain.gear.application;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;
import xyz.ncookie.stargazer.domain.gear.application.dto.SaveGearSetCommand;
import xyz.ncookie.stargazer.domain.gear.domain.GearDomainService;
import xyz.ncookie.stargazer.domain.gear.dto.response.GearSetResponse;
import xyz.ncookie.stargazer.domain.gear.entity.GearSet;
import xyz.ncookie.stargazer.domain.member.domain.MemberDomainService;

@Service
@RequiredArgsConstructor
public class GearApplicationService {

	private final GearDomainService gearDomainService;
	private final MemberDomainService memberDomainService;

	@Transactional(readOnly = true)
	public List<GearSetResponse> findMine(Long memberId) {
		return gearDomainService.findMine(memberId).stream().map(GearSetResponse::from).toList();
	}

	@Transactional
	public GearSetResponse create(SaveGearSetCommand command) {
		return GearSetResponse.from(gearDomainService.create(
			memberDomainService.findById(command.memberId()),
			command.name(), command.body(), command.lens(), command.extras()));
	}

	@Transactional
	public GearSetResponse update(Long gearSetId, SaveGearSetCommand command) {
		GearSet gearSet = gearDomainService.findMineById(command.memberId(), gearSetId);
		gearSet.rewrite(command.name(), command.body(), command.lens(), command.extras());
		return GearSetResponse.from(gearSet);
	}

	@Transactional
	public void delete(Long memberId, Long gearSetId) {
		gearDomainService.delete(gearDomainService.findMineById(memberId, gearSetId));
	}
}
