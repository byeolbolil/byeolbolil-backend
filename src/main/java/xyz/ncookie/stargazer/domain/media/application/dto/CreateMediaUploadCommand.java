package xyz.ncookie.stargazer.domain.media.application.dto;

import java.time.LocalDate;

import xyz.ncookie.stargazer.domain.gear.domain.GearDomainService;
import xyz.ncookie.stargazer.domain.media.dto.request.CreateMediaUploadRequest;
import xyz.ncookie.stargazer.domain.media.entity.MediaKind;
import xyz.ncookie.stargazer.domain.media.entity.ReportMedia.ShotInfo;

/** 붙일 후기는 reportId나 spotId와 nightDate 가운데 하나로 고른다 */
public record CreateMediaUploadCommand(
	Long memberId,
	Long reportId,
	Long spotId,
	LocalDate nightDate,
	MediaKind kind,
	String contentType,
	long size,
	long thumbSize,
	int width,
	int height,
	Double durationSeconds,
	ShotInfo shot,
	Long gearSetId
) {

	/** 명소와 밤으로 고른 명소 후기. 촬영 정보의 빈 글자는 null로 둔다 */
	public static CreateMediaUploadCommand from(Long memberId, Long spotId, LocalDate nightDate,
		CreateMediaUploadRequest request) {
		return of(memberId, null, spotId, nightDate, request);
	}

	/** 후기 ID로 고른 후기. 좌표 후기는 이쪽으로만 붙인다 */
	public static CreateMediaUploadCommand forReport(Long memberId, Long reportId, CreateMediaUploadRequest request) {
		return of(memberId, reportId, null, null, request);
	}

	private static CreateMediaUploadCommand of(Long memberId, Long reportId, Long spotId, LocalDate nightDate,
		CreateMediaUploadRequest request) {
		CreateMediaUploadRequest.ShotInfoRequest s = request.shot();
		ShotInfo shot = (s == null) ? ShotInfo.EMPTY : new ShotInfo(
			GearDomainService.clean(s.camera()), GearDomainService.clean(s.lens()),
			s.iso(), s.exposureSeconds(), s.fNumber(), s.focalLengthMm());
		return new CreateMediaUploadCommand(memberId, reportId, spotId, nightDate, request.kind(),
			request.contentType(), request.size(), request.thumbSize(), request.width(), request.height(),
			request.durationSeconds(), shot, request.gearSetId());
	}
}
