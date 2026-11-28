package xyz.ncookie.stargazer.domain.report.application;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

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
public class ReportApplicationService {

	private final ReportDomainService reportDomainService;
	private final ObservationSpotDomainService observationSpotDomainService;
	private final MemberDomainService memberDomainService;
	private final TransactionTemplate transactionTemplate;

	public ReportApplicationService(
		ReportDomainService reportDomainService,
		ObservationSpotDomainService observationSpotDomainService,
		MemberDomainService memberDomainService,
		PlatformTransactionManager transactionManager
	) {
		this.reportDomainService = reportDomainService;
		this.observationSpotDomainService = observationSpotDomainService;
		this.memberDomainService = memberDomainService;
		this.transactionTemplate = new TransactionTemplate(transactionManager);
	}

	/**
	 * 같은 밤의 후기를 남기거나 고쳐 쓴다. 같은 요청이 동시에 오면(앱의 재시도, 두 기기) 둘 다 빈 것을 보고 넣으려다
	 * 하나가 유니크 키에 걸린다. 그 트랜잭션은 되돌릴 수밖에 없으니 새 트랜잭션에서 한 번 더 해서, 먼저 들어간 줄을
	 * 고쳐 쓴다. 그래서 PUT이 동시에 와도 멱등이다.
	 */
	public ReportResponse save(SaveReportCommand command) {
		try {
			return transactionTemplate.execute(status -> saveOnce(command));
		} catch (DataIntegrityViolationException duplicate) {
			return transactionTemplate.execute(status -> saveOnce(command));
		}
	}

	private ReportResponse saveOnce(SaveReportCommand command) {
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
