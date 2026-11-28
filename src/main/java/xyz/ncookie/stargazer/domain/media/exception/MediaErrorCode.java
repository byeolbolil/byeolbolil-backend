package xyz.ncookie.stargazer.domain.media.exception;

import org.springframework.http.HttpStatus;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import xyz.ncookie.stargazer.global.exception.ErrorCode;

@Getter
@RequiredArgsConstructor
public enum MediaErrorCode implements ErrorCode {

	MEDIA_DISABLED(HttpStatus.SERVICE_UNAVAILABLE, "사진 올리기를 지금 쓸 수 없습니다."),
	MEDIA_NOT_FOUND(HttpStatus.NOT_FOUND, "사진이나 영상을 찾을 수 없습니다."),
	MEDIA_FORBIDDEN(HttpStatus.FORBIDDEN, "다른 사람이 올린 사진입니다."),
	MEDIA_LIMIT_PER_REPORT(HttpStatus.BAD_REQUEST, "후기 하나에 사진과 영상을 합쳐 세 개까지 붙일 수 있습니다."),
	DAILY_PHOTO_LIMIT(HttpStatus.TOO_MANY_REQUESTS, "사진은 하루 20장까지 올릴 수 있습니다."),
	DAILY_VIDEO_LIMIT(HttpStatus.TOO_MANY_REQUESTS, "영상은 하루 다섯 개까지 올릴 수 있습니다."),
	MEDIA_TYPE_UNSUPPORTED(HttpStatus.BAD_REQUEST, "사진은 JPEG, 영상은 MP4나 MOV만 올릴 수 있습니다."),
	MEDIA_TOO_LARGE(HttpStatus.BAD_REQUEST, "사진은 한 장 3MB, 영상은 50MB까지 올릴 수 있습니다."),
	VIDEO_TOO_LONG(HttpStatus.BAD_REQUEST, "영상은 30초까지 올릴 수 있습니다."),
	MEDIA_NOT_UPLOADED(HttpStatus.BAD_REQUEST, "파일이 아직 올라가지 않았습니다."),
	MEDIA_UPLOAD_MISMATCH(HttpStatus.BAD_REQUEST, "올라간 파일이 알려 준 크기나 형식과 다릅니다."),
	CANNOT_FLAG_OWN(HttpStatus.BAD_REQUEST, "내가 올린 사진은 신고할 수 없습니다."),
	FLAG_DUPLICATED(HttpStatus.CONFLICT, "이미 신고한 사진입니다."),
	;

	private final HttpStatus status;
	private final String message;
}
