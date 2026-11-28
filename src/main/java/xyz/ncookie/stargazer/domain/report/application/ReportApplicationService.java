package xyz.ncookie.stargazer.domain.report.application;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import xyz.ncookie.stargazer.domain.media.domain.MediaDomainService;
import xyz.ncookie.stargazer.domain.media.dto.response.MediaResponse;
import xyz.ncookie.stargazer.domain.media.entity.ReportMedia;
import xyz.ncookie.stargazer.domain.member.domain.MemberDomainService;
import xyz.ncookie.stargazer.domain.member.entity.Member;
import xyz.ncookie.stargazer.domain.report.application.dto.SaveReportCommand;
import xyz.ncookie.stargazer.domain.report.domain.ReportDomainService;
import xyz.ncookie.stargazer.domain.report.dto.response.ReportResponse;
import xyz.ncookie.stargazer.domain.report.dto.response.SpotReportsResponse;
import xyz.ncookie.stargazer.domain.report.entity.ObservationReport;
import xyz.ncookie.stargazer.domain.report.entity.ReportOutcome;
import xyz.ncookie.stargazer.domain.spot.domain.ObservationSpotDomainService;
import xyz.ncookie.stargazer.domain.spot.entity.ObservationSpot;

/**
 * 명소에 다녀온 사람이 남기는 관측 후기. 고르는 것에 더해, 사진을 붙이면 글을 함께 적는다
 * (docs/decisions.md 2026-11-27 "관측 후기: 글 없이 고르는 것만 받는다", 2026-11-29 "사진과 영상 후기").
 */
@Service
public class ReportApplicationService {

	private final ReportDomainService reportDomainService;
	private final ObservationSpotDomainService observationSpotDomainService;
	private final MemberDomainService memberDomainService;
	private final MediaDomainService mediaDomainService;
	private final TransactionTemplate transactionTemplate;

	public ReportApplicationService(
		ReportDomainService reportDomainService,
		ObservationSpotDomainService observationSpotDomainService,
		MemberDomainService memberDomainService,
		MediaDomainService mediaDomainService,
		PlatformTransactionManager transactionManager
	) {
		this.reportDomainService = reportDomainService;
		this.observationSpotDomainService = observationSpotDomainService;
		this.memberDomainService = memberDomainService;
		this.mediaDomainService = mediaDomainService;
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

		ObservationReport report = reportDomainService.save(
			member, spot, command.nightDate(), command.outcome(), command.conditions(), command.text());
		return toMine(report, mediaDomainService.findReadyByReport(List.of(report.getId())));
	}

	/** 후기와 붙은 사진을 함께 지운다 */
	@Transactional
	public void delete(Long memberId, Long spotId, LocalDate nightDate) {
		observationSpotDomainService.findById(spotId);
		ObservationReport report = reportDomainService.findOwn(memberId, spotId, nightDate);
		mediaDomainService.deleteAllOfReport(report.getId());
		reportDomainService.delete(report);
	}

	/** 로그인하지 않았으면 memberId가 null이고 내 후기가 비어 있다 */
	@Transactional(readOnly = true)
	public SpotReportsResponse getReports(Long spotId, Long memberId) {
		ObservationSpot spot = observationSpotDomainService.findById(spotId);
		reportDomainService.validateReportable(spot);

		Map<ReportOutcome, Long> counts = reportDomainService.countByOutcome(spotId);
		List<ObservationReport> recentReports = reportDomainService.findRecent(spotId);
		List<ObservationReport> mineReports = (memberId == null) ? List.of()
			: reportDomainService.findMine(memberId, spotId);

		Map<Long, List<ReportMedia>> media = mediaDomainService.findReadyByReport(
			java.util.stream.Stream.concat(recentReports.stream(), mineReports.stream())
				.map(ObservationReport::getId).distinct().toList());

		List<ReportResponse> recent = recentReports.stream().map(report -> toPublic(report, media)).toList();
		List<ReportResponse> mine = mineReports.stream().map(report -> toMine(report, media)).toList();

		long total = counts.values().stream().mapToLong(Long::longValue).sum();
		return new SpotReportsResponse(spotId, total, counts, recent, mine);
	}

	/**
	 * 남에게 보이는 후기. 가려진 사진은 빼고, 글은 보이는 사진이 있고 가려진 사진이 없을 때만 보인다.
	 * 신고는 사진마다 받는데 글도 그 사진과 함께 신고되는 것으로 보기 때문이다.
	 */
	private ReportResponse toPublic(ObservationReport report, Map<Long, List<ReportMedia>> media) {
		List<ReportMedia> attached = media.getOrDefault(report.getId(), List.of());
		List<MediaResponse> visible = attached.stream().filter(ReportMedia::isVisible)
			.map(m -> MediaResponse.from(m, mediaDomainService::publicUrl)).toList();
		boolean anyHidden = attached.stream().anyMatch(ReportMedia::isHidden);
		String text = (!visible.isEmpty() && !anyHidden) ? report.getText() : null;
		return ReportResponse.from(report, text, visible);
	}

	/** 내 후기. 글과 가려진 사진도 모두 보인다 */
	private ReportResponse toMine(ObservationReport report, Map<Long, List<ReportMedia>> media) {
		List<MediaResponse> attached = media.getOrDefault(report.getId(), List.of()).stream()
			.map(m -> MediaResponse.from(m, mediaDomainService::publicUrl)).toList();
		return ReportResponse.from(report, report.getText(), attached);
	}
}
