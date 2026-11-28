package xyz.ncookie.stargazer.domain.media.application.dto;

import java.time.LocalDate;

import xyz.ncookie.stargazer.domain.gear.domain.GearDomainService;
import xyz.ncookie.stargazer.domain.media.dto.request.CreateMediaUploadRequest;
import xyz.ncookie.stargazer.domain.media.entity.MediaKind;
import xyz.ncookie.stargazer.domain.media.entity.ReportMedia.ShotInfo;

public record CreateMediaUploadCommand(
	Long memberId,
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

	/** 촬영 정보의 빈 글자는 null로 둔다 */
	public static CreateMediaUploadCommand from(Long memberId, Long spotId, LocalDate nightDate,
		CreateMediaUploadRequest request) {
		CreateMediaUploadRequest.ShotInfoRequest s = request.shot();
		ShotInfo shot = (s == null) ? ShotInfo.EMPTY : new ShotInfo(
			GearDomainService.clean(s.camera()), GearDomainService.clean(s.lens()),
			s.iso(), s.exposureSeconds(), s.fNumber(), s.focalLengthMm());
		return new CreateMediaUploadCommand(memberId, spotId, nightDate, request.kind(), request.contentType(),
			request.size(), request.thumbSize(), request.width(), request.height(), request.durationSeconds(),
			shot, request.gearSetId());
	}
}
