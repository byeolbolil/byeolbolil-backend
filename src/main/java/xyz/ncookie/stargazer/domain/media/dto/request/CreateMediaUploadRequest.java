package xyz.ncookie.stargazer.domain.media.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import xyz.ncookie.stargazer.domain.media.entity.MediaKind;

@Schema(description = "올릴 사진이나 영상. 바이트는 보내지 않고, 받은 주소로 브라우저가 바로 올린다")
public record CreateMediaUploadRequest(

	@Schema(description = "PHOTO 사진, VIDEO 영상", example = "PHOTO", requiredMode = Schema.RequiredMode.REQUIRED)
	@NotNull
	MediaKind kind,

	@Schema(description = "본 파일의 형식. 사진은 image/jpeg, 영상은 video/mp4나 video/quicktime",
		example = "image/jpeg", requiredMode = Schema.RequiredMode.REQUIRED)
	@NotBlank
	String contentType,

	@Schema(description = "본 파일의 바이트 수. 사진 3MB, 영상 50MB까지", example = "1843200",
		requiredMode = Schema.RequiredMode.REQUIRED)
	@NotNull
	@Positive
	Long size,

	@Schema(description = "작은 사진(사진은 긴 변 480px, 영상은 첫 화면)의 바이트 수. JPEG이고 512KB까지", example = "61440",
		requiredMode = Schema.RequiredMode.REQUIRED)
	@NotNull
	@Positive
	Long thumbSize,

	@Schema(description = "본 파일의 가로 픽셀", example = "2048", requiredMode = Schema.RequiredMode.REQUIRED)
	@NotNull
	@Positive
	@Max(20000)
	Integer width,

	@Schema(description = "본 파일의 세로 픽셀", example = "1365", requiredMode = Schema.RequiredMode.REQUIRED)
	@NotNull
	@Positive
	@Max(20000)
	Integer height,

	@Schema(description = "영상의 길이(초). 영상이면 꼭 보낸다. 30초까지", example = "12.5")
	@Positive
	Double durationSeconds,

	@Schema(description = "사진 파일에서 읽은 촬영 정보. 없으면 뺀다")
	@Valid
	ShotInfoRequest shot,

	@Schema(description = "고른 장비 묶음의 ID. 고르지 않았으면 뺀다", example = "3")
	Long gearSetId
) {

	@Schema(description = "촬영 정보. 위치는 받지 않는다. 모르는 칸은 뺀다")
	public record ShotInfoRequest(

		@Schema(description = "기종. 40자까지", example = "SONY ILCE-7M4")
		@Size(max = 40)
		String camera,

		@Schema(description = "렌즈. 40자까지", example = "FE 14mm F1.8 GM")
		@Size(max = 40)
		String lens,

		@Schema(description = "ISO 감도", example = "3200")
		@Positive
		@Max(10_000_000)
		Integer iso,

		@Schema(description = "셔터 속도(초)", example = "15")
		@Positive
		@Max(100_000)
		Double exposureSeconds,

		@Schema(description = "조리개 값", example = "1.8")
		@Positive
		@Max(1000)
		Double fNumber,

		@Schema(description = "초점 거리(mm)", example = "14")
		@Positive
		@Max(100_000)
		Double focalLengthMm
	) {
	}
}
