package xyz.ncookie.stargazer.domain.media.exception;

import org.springframework.http.HttpStatus;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import xyz.ncookie.stargazer.global.exception.ErrorCode;

@Getter
@RequiredArgsConstructor
public enum MediaErrorCode implements ErrorCode {

	MEDIA_DISABLED(HttpStatus.SERVICE_UNAVAILABLE, "지금은 사진을 올릴 수 없어요."),
	MEDIA_NOT_FOUND(HttpStatus.NOT_FOUND, "없는 사진이나 영상이에요."),
	MEDIA_FORBIDDEN(HttpStatus.FORBIDDEN, "다른 사람이 올린 사진이에요."),
	MEDIA_LIMIT_PER_REPORT(HttpStatus.BAD_REQUEST, "후기 하나에 사진과 영상은 합쳐서 20개까지예요."),
	DAILY_PHOTO_LIMIT(HttpStatus.TOO_MANY_REQUESTS, "사진은 하루 60장까지 올릴 수 있어요."),
	DAILY_VIDEO_LIMIT(HttpStatus.TOO_MANY_REQUESTS, "영상은 하루 5개까지 올릴 수 있어요."),
	MEDIA_TYPE_UNSUPPORTED(HttpStatus.BAD_REQUEST, "사진은 JPEG, 영상은 MP4나 MOV만 올릴 수 있어요."),
	MEDIA_TOO_LARGE(HttpStatus.BAD_REQUEST, "사진은 한 장 3MB, 영상은 50MB까지 올릴 수 있어요."),
	VIDEO_TOO_LONG(HttpStatus.BAD_REQUEST, "영상은 30초까지 올릴 수 있어요."),
	MEDIA_NOT_UPLOADED(HttpStatus.BAD_REQUEST, "파일이 아직 올라가지 않았어요."),
	MEDIA_UPLOAD_MISMATCH(HttpStatus.BAD_REQUEST, "올린 파일의 크기나 형식이 맞지 않아요. 다시 올려 주세요."),
	CANNOT_FLAG_OWN(HttpStatus.BAD_REQUEST, "내가 올린 사진은 신고할 수 없어요."),
	FLAG_DUPLICATED(HttpStatus.CONFLICT, "이미 신고한 사진이에요."),
	;

	private final HttpStatus status;
	private final String message;
}
