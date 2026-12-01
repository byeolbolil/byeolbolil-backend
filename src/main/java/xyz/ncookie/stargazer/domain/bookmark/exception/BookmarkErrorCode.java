package xyz.ncookie.stargazer.domain.bookmark.exception;

import org.springframework.http.HttpStatus;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import xyz.ncookie.stargazer.global.exception.ErrorCode;

@Getter
@RequiredArgsConstructor
public enum BookmarkErrorCode implements ErrorCode {

	BOOKMARK_NOT_FOUND(HttpStatus.NOT_FOUND, "없는 북마크입니다."),
	INVALID_BOOKMARK_TYPE(HttpStatus.BAD_REQUEST, "북마크 종류와 보낸 값이 맞지 않습니다."),
	ALREADY_BOOKMARKED(HttpStatus.CONFLICT, "이미 북마크한 명소입니다."),
	BOOKMARK_FORBIDDEN(HttpStatus.FORBIDDEN, "다른 사람의 북마크입니다."),
	;

	private final HttpStatus status;
	private final String message;
}
