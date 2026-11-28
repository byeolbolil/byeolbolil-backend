package xyz.ncookie.stargazer.domain.media.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "한 번 쓰는 업로드 주소 둘. 같은 Content-Type으로 알려 준 크기를 정확히 PUT 해야 한다")
public record MediaUploadResponse(

	@Schema(description = "올린 뒤 완료를 알릴 때 쓰는 ID", example = "41")
	Long mediaId,

	@Schema(description = "본 파일을 PUT 할 주소")
	String uploadUrl,

	@Schema(description = "본 파일을 PUT 할 때 보낼 Content-Type", example = "image/jpeg")
	String contentType,

	@Schema(description = "작은 사진(영상이면 첫 화면)을 PUT 할 주소. Content-Type은 image/jpeg")
	String thumbUploadUrl,

	@Schema(description = "두 주소가 만료되는 시각", example = "2026-11-28T12:15:00Z")
	String expiresAt
) {
}
