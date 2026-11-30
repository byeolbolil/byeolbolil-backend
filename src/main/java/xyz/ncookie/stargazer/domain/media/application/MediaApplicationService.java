package xyz.ncookie.stargazer.domain.media.application;

import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import lombok.extern.slf4j.Slf4j;
import xyz.ncookie.stargazer.domain.gear.domain.GearDomainService;
import xyz.ncookie.stargazer.domain.gear.entity.GearSet;
import xyz.ncookie.stargazer.domain.media.application.dto.CreateMediaUploadCommand;
import xyz.ncookie.stargazer.domain.media.domain.MediaDomainService;
import xyz.ncookie.stargazer.domain.media.domain.MediaDomainService.CompletionCheck;
import xyz.ncookie.stargazer.domain.media.dto.response.HiddenMediaResponse;
import xyz.ncookie.stargazer.domain.media.dto.response.MediaResponse;
import xyz.ncookie.stargazer.domain.media.dto.response.MediaUploadResponse;
import xyz.ncookie.stargazer.domain.media.entity.FlagReason;
import xyz.ncookie.stargazer.domain.media.entity.ReportMedia;
import xyz.ncookie.stargazer.domain.media.entity.ReportMedia.GearSnapshot;
import xyz.ncookie.stargazer.domain.media.exception.MediaErrorCode;
import xyz.ncookie.stargazer.domain.media.exception.MediaException;
import xyz.ncookie.stargazer.domain.media.storage.MediaStorage.PresignedUpload;
import xyz.ncookie.stargazer.domain.member.domain.MemberDomainService;
import xyz.ncookie.stargazer.domain.member.entity.Member;
import xyz.ncookie.stargazer.domain.report.domain.ReportDomainService;
import xyz.ncookie.stargazer.domain.report.entity.ObservationReport;
import xyz.ncookie.stargazer.domain.spot.domain.ObservationSpotDomainService;

/**
 * 후기에 사진과 영상을 붙이는 흐름. 서버는 바이트를 받지 않는다. 업로드 주소를 내주고, 브라우저가 R2에 올린 뒤 완료를
 * 알리면 그때 크기와 형식을 확인해 붙인다(docs/decisions.md 2026-11-29 "사진과 영상 후기").
 */
@Slf4j
@Service
public class MediaApplicationService {

	private final MediaDomainService mediaDomainService;
	private final ReportDomainService reportDomainService;
	private final ObservationSpotDomainService observationSpotDomainService;
	private final MemberDomainService memberDomainService;
	private final GearDomainService gearDomainService;
	private final TransactionTemplate transactionTemplate;

	public MediaApplicationService(
		MediaDomainService mediaDomainService,
		ReportDomainService reportDomainService,
		ObservationSpotDomainService observationSpotDomainService,
		MemberDomainService memberDomainService,
		GearDomainService gearDomainService,
		PlatformTransactionManager transactionManager
	) {
		this.mediaDomainService = mediaDomainService;
		this.reportDomainService = reportDomainService;
		this.observationSpotDomainService = observationSpotDomainService;
		this.memberDomainService = memberDomainService;
		this.gearDomainService = gearDomainService;
		this.transactionTemplate = new TransactionTemplate(transactionManager);
	}

	/**
	 * 후기를 먼저 남긴 사람만 그 후기에 붙인다. 후기 없이 사진만 올리지 않는다.
	 * 회원 줄을 먼저 잠근다. 후기의 칸 수와 하루 개수는 세고 나서 쓰므로, 같은 회원이 동시에 보낸 요청이 모두 세기를 통과해
	 * 한도를 넘기지 않게 한 번에 하나씩 돌린다. 후기는 그 회원의 것이라 회원 잠금 하나로 두 규칙이 다 지켜진다.
	 */
	@Transactional
	public MediaUploadResponse createUpload(CreateMediaUploadCommand command) {
		mediaDomainService.validateStorageEnabled();
		Member member = memberDomainService.findByIdForUpdate(command.memberId());
		ObservationReport report = findTargetReport(command);
		mediaDomainService.validateFile(command.kind(), command.contentType(), command.size(), command.thumbSize(),
			command.durationSeconds());
		mediaDomainService.validateReportSlots(report.getId());
		mediaDomainService.validateDailyLimit(command.memberId(), command.kind());

		GearSnapshot gear = GearSnapshot.NONE;
		if (command.gearSetId() != null) {
			GearSet set = gearDomainService.findMineById(command.memberId(), command.gearSetId());
			gear = new GearSnapshot(set.getName(), set.getBody(), set.getLens(), set.getExtras());
		}

		ReportMedia media = mediaDomainService.create(report, member, command.kind(), command.contentType(),
			command.size(), command.thumbSize(), command.width(), command.height(), command.durationSeconds(),
			command.shot(), gear);
		PresignedUpload main = mediaDomainService.presignMain(media);
		PresignedUpload thumb = mediaDomainService.presignThumb(media);
		return new MediaUploadResponse(media.getId(), main.url(), media.getContentType(), thumb.url(),
			main.expiresAt().toString());
	}

	/** 후기 ID로 고르면 명소 후기든 좌표 후기든 내 것이어야 하고, 명소와 밤으로 고르면 그 밤의 내 명소 후기다 */
	private ObservationReport findTargetReport(CreateMediaUploadCommand command) {
		if (command.reportId() != null) {
			return reportDomainService.findOwnById(command.memberId(), command.reportId());
		}
		observationSpotDomainService.findById(command.spotId());
		return reportDomainService.findOwn(command.memberId(), command.spotId(), command.nightDate());
	}

	/**
	 * 올렸다는 알림. 확인과 그 결과(완료 표시나 잘못 올라간 것의 삭제)를 커밋한 뒤에 오류를 던져야 삭제가 되돌려지지 않는다.
	 */
	public MediaResponse complete(Long memberId, Long mediaId) {
		CompletionResult result = transactionTemplate.execute(status -> {
			ReportMedia media = mediaDomainService.findMine(memberId, mediaId);
			CompletionCheck check = mediaDomainService.check(media);
			if (check == CompletionCheck.MISMATCH) {
				mediaDomainService.delete(media);
				return new CompletionResult(check, null);
			}
			return new CompletionResult(check,
				check == CompletionCheck.READY ? MediaResponse.from(media, mediaDomainService::publicUrl) : null);
		});
		switch (result.check()) {
			case NOT_UPLOADED -> throw new MediaException(MediaErrorCode.MEDIA_NOT_UPLOADED, "mediaId=" + mediaId);
			case MISMATCH -> throw new MediaException(MediaErrorCode.MEDIA_UPLOAD_MISMATCH, "mediaId=" + mediaId);
			default -> {
				return result.response();
			}
		}
	}

	private record CompletionResult(CompletionCheck check, MediaResponse response) {
	}

	/** 내가 올린 것을 지운다. 올리는 중인 것도 된다 */
	@Transactional
	public void delete(Long memberId, Long mediaId) {
		mediaDomainService.delete(mediaDomainService.findMine(memberId, mediaId));
	}

	@Transactional
	public void flag(Long memberId, Long mediaId, FlagReason reason) {
		ReportMedia media = mediaDomainService.findById(mediaId);
		Long reportId = media.getReport().getId();
		Member member = memberDomainService.findById(memberId);
		if (mediaDomainService.flag(media, member, reason)) {
			// 사진이 개인 위치를 드러낸다는 신고일 수 있으니 그 후기의 정확한 위치도 함께 거둔다
			reportDomainService.withholdLocation(reportId);
			log.info("사진 {}이 신고 {}건으로 가려졌다", mediaId, MediaDomainService.HIDE_THRESHOLD);
		}
	}

	@Transactional(readOnly = true)
	public List<HiddenMediaResponse> findHidden(Long adminId) {
		memberDomainService.validateAdmin(memberDomainService.findById(adminId));
		List<ReportMedia> hidden = mediaDomainService.findHidden();
		Map<Long, Map<FlagReason, Long>> flags = mediaDomainService.countFlags(
			hidden.stream().map(ReportMedia::getId).toList());
		return hidden.stream().map(media -> {
			ObservationReport report = media.getReport();
			return new HiddenMediaResponse(
				MediaResponse.from(media, mediaDomainService::publicUrl),
				report.getId(),
				report.isSpotReport() ? report.getSpot().getId() : null,
				report.isSpotReport() ? report.getSpot().getTitle() : null,
				report.getAreaName(),
				report.getNightDate().toString(),
				media.getMember().getId(),
				media.getMember().getNickname(),
				report.getText(),
				flags.getOrDefault(media.getId(), Map.of()));
		}).toList();
	}

	@Transactional
	public void restore(Long adminId, Long mediaId) {
		memberDomainService.validateAdmin(memberDomainService.findById(adminId));
		ReportMedia media = mediaDomainService.findById(mediaId);
		Long reportId = media.getReport().getId();
		mediaDomainService.restore(media);
		if (!mediaDomainService.hasHidden(reportId)) {
			reportDomainService.releaseLocation(reportId);
		}
		log.info("관리자 {}가 사진 {}을 되살렸다", adminId, mediaId);
	}

	@Transactional
	public void deleteByAdmin(Long adminId, Long mediaId) {
		memberDomainService.validateAdmin(memberDomainService.findById(adminId));
		mediaDomainService.delete(mediaDomainService.findById(mediaId));
		log.info("관리자 {}가 사진 {}을 지웠다", adminId, mediaId);
	}

	/** 하루 넘게 완료되지 않은 업로드를 지운다 */
	@Transactional
	public int cleanupStalePending() {
		int deleted = mediaDomainService.deleteStalePending();
		if (deleted > 0) {
			log.info("완료되지 않은 업로드 {}개를 지웠다", deleted);
		}
		return deleted;
	}

	/** 업로드 주소가 끝났는데 사진 줄이 없는 열쇠의 파일을 지운다 */
	@Transactional
	public int sweepExpiredGrants() {
		int orphans = mediaDomainService.sweepExpiredGrants();
		if (orphans > 0) {
			log.warn("지운 사진의 업로드 주소로 올라온 것을 포함해 줄 없는 열쇠 {}개의 파일을 지웠다", orphans);
		}
		return orphans;
	}
}
