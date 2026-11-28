package xyz.ncookie.stargazer.domain.report.application;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;
import xyz.ncookie.stargazer.domain.member.domain.MemberDomainService;
import xyz.ncookie.stargazer.domain.member.entity.Member;
import xyz.ncookie.stargazer.domain.report.application.dto.SaveReportCommand;
import xyz.ncookie.stargazer.domain.report.domain.ReportDomainService;
import xyz.ncookie.stargazer.domain.report.dto.response.ReportResponse;
import xyz.ncookie.stargazer.domain.report.dto.response.SpotReportsResponse;
import xyz.ncookie.stargazer.domain.report.entity.ReportOutcome;
import xyz.ncookie.stargazer.domain.spot.domain.ObservationSpotDomainService;
import xyz.ncookie.stargazer.domain.spot.entity.ObservationSpot;

/**
 * 명소에 다녀온 사람이 남기는 관측 후기. 글과 사진 없이 고르는 것만 받는다
 * (docs/decisions.md 2026-11-27 "관측 후기: 글 없이 고르는 것만 받는다").
 */
@Service
@RequiredArgsConstructor
public class ReportApplicationService {

	private final ReportDomainService reportDomainService;
	private final ObservationSpotDomainService observationSpotDomainService;
	private final MemberDomainService memberDomainService;

	@Transactional
	public ReportResponse save(SaveReportCommand command) {
		ObservationSpot spot = observationSpotDomainService.findById(command.spotId());
		reportDomainService.validateReportable(spot);
		reportDomainService.validateNight(command.nightDate());
		Member member = memberDomainService.findById(command.memberId());

		return ReportResponse.from(reportDomainService.save(
			member, spot, command.nightDate(), command.outcome(), command.conditions()));
	}

	@Transactional
	public void delete(Long memberId, Long spotId, LocalDate nightDate) {
		observationSpotDomainService.findById(spotId);
		reportDomainService.delete(memberId, spotId, nightDate);
	}

	/** 로그인하지 않았으면 memberId가 null이고 내 후기가 비어 있다 */
	@Transactional(readOnly = true)
	public SpotReportsResponse getReports(Long spotId, Long memberId) {
		ObservationSpot spot = observationSpotDomainService.findById(spotId);
		reportDomainService.validateReportable(spot);

		Map<ReportOutcome, Long> counts = reportDomainService.countByOutcome(spotId);
		List<ReportResponse> recent = reportDomainService.findRecent(spotId).stream()
			.map(ReportResponse::from)
			.toList();
		List<ReportResponse> mine = (memberId == null) ? List.of()
			: reportDomainService.findMine(memberId, spotId).stream().map(ReportResponse::from).toList();

		long total = counts.values().stream().mapToLong(Long::longValue).sum();
		return new SpotReportsResponse(spotId, total, counts, recent, mine);
	}
}
