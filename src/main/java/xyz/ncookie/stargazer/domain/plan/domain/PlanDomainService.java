package xyz.ncookie.stargazer.domain.plan.domain;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Service;

import lombok.RequiredArgsConstructor;
import xyz.ncookie.stargazer.domain.member.entity.Member;
import xyz.ncookie.stargazer.domain.plan.entity.NightPlan;
import xyz.ncookie.stargazer.domain.plan.entity.PlanSnapshot;
import xyz.ncookie.stargazer.domain.plan.entity.PlanSnapshotKind;
import xyz.ncookie.stargazer.domain.plan.entity.PlanStatus;
import xyz.ncookie.stargazer.domain.plan.exception.PlanErrorCode;
import xyz.ncookie.stargazer.domain.plan.exception.PlanException;
import xyz.ncookie.stargazer.domain.plan.model.PlannedPlace;
import xyz.ncookie.stargazer.domain.plan.repository.NightPlanRepository;
import xyz.ncookie.stargazer.domain.plan.repository.PlanSnapshotRepository;
import xyz.ncookie.stargazer.domain.recommend.model.RecommendationLevel;
import xyz.ncookie.stargazer.global.time.NightDates;

/**
 * 계획의 규칙. 날짜는 밤 추천과 같은 일곱 밤 안이고, 한 사람은 한 밤에 계획 하나만 둔다.
 */
@Service
@RequiredArgsConstructor
public class PlanDomainService {

	/** 고를 수 있는 밤의 수. 예보를 168시간 받으므로 밤 추천(NightRecommendationApplicationService)과 같은 7일이다 */
	public static final int SELECTABLE_DAYS = 7;

	/** 정책: 지난 밤의 피드백을 묻는 기간. 일주일이 지나면 기억이 흐려져 목록에서 뺀다. 출처 없음 */
	public static final int FEEDBACK_DAYS = 7;

	/** 정책: 출발지를 지우는 때. 그 밤 뒤 30일. 연결 해제 회원을 30일 뒤에 지우는 것과 맞췄다. 출처 없음 */
	public static final int ORIGIN_RETENTION_DAYS = 30;

	/**
	 * 정책: 그날 밤의 피드백을 받기 시작하는 시각. 해가 지기 전에 "다녀왔다"고 할 수는 없어서, 겨울 일몰(17시 무렵) 뒤인
	 * 18:00으로 정했다. 출처 없음
	 */
	static final LocalTime FEEDBACK_OPENS_AT = LocalTime.of(18, 0);

	private final NightPlanRepository nightPlanRepository;
	private final PlanSnapshotRepository planSnapshotRepository;

	public NightPlan save(NightPlan plan) {
		return nightPlanRepository.save(plan);
	}

	/** 계획을 정할 수 있는 밤인지. 오늘 밤부터 7일이다 */
	public void validateDate(LocalDate date, LocalDate tonight) {
		if (date.isBefore(tonight) || !date.isBefore(tonight.plusDays(SELECTABLE_DAYS))) {
			throw new PlanException(PlanErrorCode.DATE_OUT_OF_RANGE);
		}
	}

	/** 같은 밤에 다른 계획이 있으면 409. 고치는 계획 자신은 빼고 본다 */
	public void validateNoOtherPlan(Long memberId, LocalDate date, Long excludePlanId) {
		boolean exists = excludePlanId == null
			? nightPlanRepository.existsByMember_IdAndStatusAndNightDate(memberId, PlanStatus.PLANNED, date)
			: nightPlanRepository.existsByMember_IdAndStatusAndNightDateAndIdNot(
				memberId, PlanStatus.PLANNED, date, excludePlanId);
		if (exists) {
			throw new PlanException(PlanErrorCode.PLAN_EXISTS);
		}
	}

	/** 내 계획. 취소한 계획은 없는 계획과 같다 */
	public NightPlan findOwned(Long memberId, Long planId) {
		NightPlan plan = nightPlanRepository.findById(planId)
			.filter(NightPlan::isActive)
			.orElseThrow(() -> new PlanException(PlanErrorCode.PLAN_NOT_FOUND));
		if (!plan.isOwnedBy(memberId)) {
			throw new PlanException(PlanErrorCode.PLAN_FORBIDDEN);
		}
		return plan;
	}

	public NightPlan findById(Long planId) {
		return nightPlanRepository.findById(planId).orElseThrow(() -> new PlanException(PlanErrorCode.PLAN_NOT_FOUND));
	}

	/** 한 사람의 취소하지 않은 계획 가운데 from부터 to까지의 밤. 날짜순이다 */
	public List<NightPlan> findActive(Long memberId, LocalDate from, LocalDate to) {
		return nightPlanRepository.findAllByMember_IdAndStatusAndNightDateBetweenOrderByNightDateAsc(
			memberId, PlanStatus.PLANNED, from, to);
	}

	/** 좋은 밤 알림이 거를 곳. 한 사람이 from부터 to까지의 밤에 가기로 한 곳이다 */
	public List<PlannedPlace> findPlannedPlaces(Long memberId, LocalDate from, LocalDate to) {
		return findActive(memberId, from, to).stream()
			.map(plan -> new PlannedPlace(plan.getNightDate(), plan.getSpotId(), plan.getLatitude(), plan.getLongitude()))
			.toList();
	}

	/** 알림을 살필 계획. 연결을 끊은 회원의 것은 빠진다 */
	public List<NightPlan> findToWatch(LocalDate from, LocalDate to) {
		return nightPlanRepository.findAllToWatch(PlanStatus.PLANNED, from, to);
	}

	/** 피드백을 아직 받지 않았고 묻지도 건너뛰지도 않은 계획인지 */
	public boolean isFeedbackDue(NightPlan plan) {
		return plan.isActive() && plan.getFeedbackGivenAt() == null && plan.getFeedbackSkippedAt() == null;
	}

	/** 피드백을 남길 수 있는지. 그 밤이 시작한 뒤이고, 아직 남기지 않았어야 한다 */
	public void validateFeedbackOpen(NightPlan plan, Instant now) {
		if (plan.getFeedbackGivenAt() != null) {
			throw new PlanException(PlanErrorCode.FEEDBACK_EXISTS);
		}
		Instant opens = plan.getNightDate().atTime(FEEDBACK_OPENS_AT).atZone(NightDates.ZONE).toInstant();
		if (now.isBefore(opens)) {
			throw new PlanException(PlanErrorCode.FEEDBACK_TOO_EARLY);
		}
	}

	public PlanSnapshot snapshot(NightPlan plan, PlanSnapshotKind kind, RecommendationLevel level, String nightJson,
		Instant now) {
		return planSnapshotRepository.save(new PlanSnapshot(plan, kind, level, nightJson, now));
	}

	public Optional<PlanSnapshot> latestSnapshot(Long planId) {
		return planSnapshotRepository.findFirstByPlan_IdOrderByTakenAtDescIdDesc(planId);
	}

	/** 그 밤이 지난 지 30일이 된 계획의 출발지를 지운다 */
	public int eraseOldOrigins(LocalDate today) {
		List<NightPlan> plans = nightPlanRepository.findAllWithOriginBefore(today.minusDays(ORIGIN_RETENTION_DAYS));
		plans.forEach(NightPlan::eraseOrigin);
		return plans.size();
	}

	public List<Long> findIdsByMemberId(Long memberId) {
		return nightPlanRepository.findIdsByMemberId(memberId);
	}

	/** 탈퇴하는 회원의 계획과 그 기록. 회원을 가리키므로 회원보다 먼저 지운다 */
	public void deleteAllByMemberId(Long memberId) {
		planSnapshotRepository.deleteAllByMemberId(memberId);
		nightPlanRepository.deleteAllByMemberId(memberId);
	}

	public NightPlan create(Member member, LocalDate date, Long spotId, String name, double latitude, double longitude,
		Instant now) {
		return nightPlanRepository.save(new NightPlan(member, date, spotId, name, latitude, longitude, now));
	}
}
