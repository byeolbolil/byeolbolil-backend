package xyz.ncookie.stargazer.domain.gear.domain;

import java.time.Clock;
import java.util.List;

import org.springframework.stereotype.Service;

import lombok.RequiredArgsConstructor;
import xyz.ncookie.stargazer.domain.gear.entity.GearSet;
import xyz.ncookie.stargazer.domain.gear.exception.GearErrorCode;
import xyz.ncookie.stargazer.domain.gear.exception.GearException;
import xyz.ncookie.stargazer.domain.gear.repository.GearSetRepository;
import xyz.ncookie.stargazer.domain.member.entity.Member;

/**
 * 장비 묶음의 규칙. 한 사람이 20개까지 저장하고, 자기 것만 고르고 고치고 지운다.
 */
@Service
@RequiredArgsConstructor
public class GearDomainService {

	// 정책: 한 사람이 저장하는 묶음의 수. 폰 하나와 카메라 몇 대의 조합을 넉넉히 담는 수로 정했다. 근거 자료는 없다
	static final int MAX_SETS_PER_MEMBER = 20;

	private final GearSetRepository gearSetRepository;
	private final Clock clock;

	public List<GearSet> findMine(Long memberId) {
		return gearSetRepository.findAllByMember_IdOrderByIdAsc(memberId);
	}

	public GearSet create(Member member, String name, String body, String lens, String extras) {
		if (gearSetRepository.countByMember_Id(member.getId()) >= MAX_SETS_PER_MEMBER) {
			throw new GearException(GearErrorCode.GEAR_SET_LIMIT, "memberId=" + member.getId());
		}
		return gearSetRepository.save(new GearSet(member, name, body, lens, extras, clock.instant()));
	}

	/** 내 묶음을 찾는다. 없으면 404, 남의 것이면 403이다 */
	public GearSet findMineById(Long memberId, Long gearSetId) {
		GearSet gearSet = gearSetRepository.findById(gearSetId)
			.orElseThrow(() -> new GearException(GearErrorCode.GEAR_SET_NOT_FOUND, "gearSetId=" + gearSetId));
		if (!gearSet.getMember().getId().equals(memberId)) {
			throw new GearException(GearErrorCode.GEAR_SET_FORBIDDEN, "gearSetId=" + gearSetId);
		}
		return gearSet;
	}

	public void delete(GearSet gearSet) {
		gearSetRepository.delete(gearSet);
	}

	/** 탈퇴한 회원의 묶음을 모두 지운다 */
	public void deleteAllByMemberId(Long memberId) {
		gearSetRepository.deleteAllByMemberId(memberId);
	}

	/** 앞뒤 공백을 떼고, 비었으면 null로 둔다 */
	public static String clean(String value) {
		if (value == null) {
			return null;
		}
		String trimmed = value.strip();
		return trimmed.isEmpty() ? null : trimmed;
	}
}
