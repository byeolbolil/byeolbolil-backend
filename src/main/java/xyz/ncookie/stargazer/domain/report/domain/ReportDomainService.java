package xyz.ncookie.stargazer.domain.report.domain;

import java.time.Clock;
import java.time.LocalDate;
import java.util.Collection;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Slice;
import org.springframework.stereotype.Service;

import lombok.RequiredArgsConstructor;
import xyz.ncookie.stargazer.domain.member.entity.Member;
import xyz.ncookie.stargazer.domain.report.entity.MoonStage;
import xyz.ncookie.stargazer.domain.report.entity.ObservationReport;
import xyz.ncookie.stargazer.domain.report.entity.ReportCondition;
import xyz.ncookie.stargazer.domain.report.entity.ReportOutcome;
import xyz.ncookie.stargazer.domain.report.exception.ReportErrorCode;
import xyz.ncookie.stargazer.domain.report.exception.ReportException;
import xyz.ncookie.stargazer.domain.report.repository.ObservationReportRepository;
import xyz.ncookie.stargazer.domain.spot.entity.ObservationSpot;
import xyz.ncookie.stargazer.global.time.NightDates;

/**
 * 관측 후기의 규칙. 어느 곳의 어느 밤에 남길 수 있는지와, 같은 밤에 다시 남기면 고쳐 쓴다는 것을 지킨다.
 */
@Service
@RequiredArgsConstructor
public class ReportDomainService {

	// 정책: 오늘 밤부터 7일 전 밤까지 남긴다. 다녀온 지 일주일이 지나면 그 밤을 또렷이 기억하기 어렵다고 보고 정한 값이다.
	// 근거 자료는 없다(docs/decisions.md 2026-11-27 "관측 후기: 글 없이 고르는 것만 받는다").
	static final int REPORTABLE_PAST_NIGHTS = 7;

	// 정책: 장소 화면에 보여 줄 최근 후기의 수. 한 화면에서 훑어볼 만큼으로 정했다
	static final int RECENT_LIMIT = 20;

	// 정책: 프로필의 후기는 한 쪽에 20개, 한 번에 50개까지 달라고 할 수 있다
	static final int PROFILE_PAGE_DEFAULT = 20;
	static final int PROFILE_PAGE_MAX = 50;
	/** 쪽 번호 상한. 쪽 번호 x 크기가 int를 넘으면 JPA가 오류를 내므로 그 앞에서 막는다 */
	static final int PROFILE_PAGE_LIMIT = 10_000;

	private final ObservationReportRepository observationReportRepository;
	private final Clock clock;

	/** 후기를 남길 수 있는 곳인지. 지금 보여 주는 열린 관측지만이다. 체험 시설과 뺀 곳은 아니다 */
	public void validateReportable(ObservationSpot spot) {
		if (!spot.isRecommendable()) {
			throw new ReportException(ReportErrorCode.SPOT_NOT_REPORTABLE, "spotId=" + spot.getId());
		}
	}

	/** 오늘 밤부터 7일 전 밤까지인지. 새벽 4시 전에는 지난 저녁에 시작한 밤이 오늘 밤이다(NightDates) */
	public void validateNight(LocalDate nightDate) {
		LocalDate tonight = NightDates.tonight(clock);
		if (nightDate.isAfter(tonight) || nightDate.isBefore(tonight.minusDays(REPORTABLE_PAST_NIGHTS))) {
			throw new ReportException(ReportErrorCode.NIGHT_OUT_OF_RANGE, "nightDate=" + nightDate);
		}
	}

	/** 같은 사람이 같은 밤에 이미 남겼으면 그 후기를 고쳐 쓴다. id는 그대로다 */
	public ObservationReport save(Member member, ObservationSpot spot, LocalDate nightDate, ReportOutcome outcome,
		Set<ReportCondition> conditions, String text) {
		return observationReportRepository
			.findByMember_IdAndSpot_IdAndNightDate(member.getId(), spot.getId(), nightDate)
			.map(report -> {
				report.rewrite(outcome, conditions, text, clock.instant());
				return report;
			})
			.orElseGet(() -> observationReportRepository.save(
				new ObservationReport(member, spot, nightDate, outcome, conditions, text, clock.instant())));
	}

	/** 그 밤에 내가 남긴 후기. 없으면 404다 */
	public ObservationReport findOwn(Long memberId, Long spotId, LocalDate nightDate) {
		return observationReportRepository
			.findByMember_IdAndSpot_IdAndNightDate(memberId, spotId, nightDate)
			.orElseThrow(() -> new ReportException(ReportErrorCode.REPORT_NOT_FOUND,
				"spotId=" + spotId + ", nightDate=" + nightDate));
	}

	/** 내 후기를 지운다. 지난 밤의 범위와 상관없이 지울 수 있다. 붙은 사진은 먼저 지워 두어야 한다 */
	public void delete(ObservationReport report) {
		observationReportRepository.delete(report);
	}

	public List<ObservationReport> findRecent(Long spotId) {
		return observationReportRepository.findRecentBySpotId(spotId, PageRequest.of(0, RECENT_LIMIT));
	}

	public List<ObservationReport> findMine(Long memberId, Long spotId) {
		return observationReportRepository.findAllByMember_IdAndSpot_IdOrderByNightDateDesc(memberId, spotId);
	}

	/** 한 회원의 후기 한 쪽. 범위 밖의 쪽 번호와 크기는 고쳐 읽는다 */
	public Slice<ObservationReport> findPageOfMember(Long memberId, int page, int size) {
		int safeSize = size < 1 ? PROFILE_PAGE_DEFAULT : Math.min(size, PROFILE_PAGE_MAX);
		return observationReportRepository.findSliceByMemberId(memberId, PageRequest.of(Math.min(Math.max(page, 0), PROFILE_PAGE_LIMIT), safeSize));
	}

	/**
	 * 회원별 다녀온 밤의 수. 같은 밤에 여러 곳을 남겨도 한 밤이고, 7일이 지난 후기도 센다. 후기가 없는 회원은 0이다.
	 * 요청마다 세지만 (member_id, night_date) 색인만 읽고 화면 하나에 회원 스무 명 안쪽이라 값을 따로 저장하지 않는다
	 * (docs/decisions.md 2026-11-29 "다녀온 밤의 달").
	 */
	public Map<Long, Long> countNights(Collection<Long> memberIds) {
		Map<Long, Long> nights = new HashMap<>();
		if (memberIds.isEmpty()) {
			return nights;
		}
		memberIds.forEach(id -> nights.put(id, 0L));
		for (Object[] row : observationReportRepository.countNightsByMemberIds(memberIds)) {
			nights.put((Long) row[0], (Long) row[1]);
		}
		return nights;
	}

	/** 회원별 달 단계 */
	public Map<Long, MoonStage> moonStages(Collection<Long> memberIds) {
		Map<Long, MoonStage> stages = new HashMap<>();
		countNights(memberIds).forEach((id, nights) -> stages.put(id, MoonStage.of(nights)));
		return stages;
	}

	/** 고른 것별 개수. 아무도 고르지 않은 것도 0으로 들어 있다 */
	public Map<ReportOutcome, Long> countByOutcome(Long spotId) {
		Map<ReportOutcome, Long> counts = new EnumMap<>(ReportOutcome.class);
		for (ReportOutcome outcome : ReportOutcome.values()) {
			counts.put(outcome, 0L);
		}
		for (Object[] row : observationReportRepository.countByOutcome(spotId)) {
			counts.put((ReportOutcome) row[0], (Long) row[1]);
		}
		return counts;
	}

	/** 탈퇴한 회원의 후기를 모두 지운다 */
	public void deleteAllByMemberId(Long memberId) {
		observationReportRepository.deleteAllByMemberId(memberId);
	}
}
