package xyz.ncookie.stargazer.domain.media.dto.response;

import java.util.function.Function;

import io.swagger.v3.oas.annotations.media.Schema;
import xyz.ncookie.stargazer.domain.media.entity.MediaKind;
import xyz.ncookie.stargazer.domain.media.entity.ReportMedia;

@Schema(description = "후기에 붙은 사진이나 영상 하나")
public record MediaResponse(

	@Schema(description = "ID", example = "41")
	Long mediaId,

	@Schema(description = "PHOTO 사진, VIDEO 영상", example = "PHOTO")
	MediaKind kind,

	@Schema(description = "본 파일 주소. 사진은 긴 변 2048px JPEG, 영상은 올린 원본",
		example = "https://img.byeolbolil.com/reports/12/0f6c.jpg")
	String url,

	@Schema(description = "목록용 작은 사진 주소. 영상이면 첫 화면", example = "https://img.byeolbolil.com/reports/12/0f6c-s.jpg")
	String thumbUrl,

	@Schema(description = "contentType", example = "image/jpeg")
	String contentType,

	@Schema(description = "가로 픽셀", example = "2048")
	int width,

	@Schema(description = "세로 픽셀", example = "1365")
	int height,

	@Schema(description = "영상의 길이(초). 사진이면 null", example = "12.5")
	Double durationSeconds,

	@Schema(description = "촬영 정보. 사진 파일에 없었으면 null")
	Shot shot,

	@Schema(description = "올릴 때 고른 장비 묶음의 그때 값. 고르지 않았으면 null")
	Gear gear,

	@Schema(description = "신고가 쌓여 가려졌는지. 내 후기(mine)에서만 true일 수 있다", example = "false")
	boolean hidden
) {

	public static MediaResponse from(ReportMedia media, Function<String, String> publicUrl) {
		ReportMedia.ShotInfo s = media.shot();
		ReportMedia.GearSnapshot g = media.gear();
		return new MediaResponse(
			media.getId(),
			media.getKind(),
			publicUrl.apply(media.getObjectKey()),
			publicUrl.apply(media.getThumbKey()),
			media.getContentType(),
			media.getWidth(),
			media.getHeight(),
			media.getDurationSeconds(),
			s.isEmpty() ? null
				: new Shot(s.camera(), s.lens(), s.iso(), s.exposureSeconds(), s.fNumber(), s.focalLengthMm()),
			g.isEmpty() ? null : new Gear(g.name(), g.body(), g.lens(), g.extras()),
			media.isHidden());
	}

	@Schema(description = "사진 파일에서 읽은 촬영 정보. 모르는 칸은 null")
	public record Shot(
		@Schema(example = "SONY ILCE-7M4") String camera,
		@Schema(example = "FE 14mm F1.8 GM") String lens,
		@Schema(example = "3200") Integer iso,
		@Schema(description = "셔터 속도(초)", example = "15") Double exposureSeconds,
		@Schema(example = "1.8") Double fNumber,
		@Schema(example = "14") Double focalLengthMm
	) {
	}

	@Schema(description = "장비 묶음의 그때 값")
	public record Gear(
		@Schema(example = "A7M4 + 14mm") String name,
		@Schema(example = "Sony A7M4") String body,
		@Schema(example = "14mm f/1.8") String lens,
		@Schema(example = "삼각대") String extras
	) {
	}
}
