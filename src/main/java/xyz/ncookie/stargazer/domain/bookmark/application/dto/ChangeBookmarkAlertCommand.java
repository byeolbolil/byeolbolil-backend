package xyz.ncookie.stargazer.domain.bookmark.application.dto;

import xyz.ncookie.stargazer.domain.bookmark.dto.request.ChangeBookmarkAlertRequest;

public record ChangeBookmarkAlertCommand(
	Long memberId,
	Long bookmarkId,
	boolean enabled
) {

	public static ChangeBookmarkAlertCommand from(Long memberId, Long bookmarkId, ChangeBookmarkAlertRequest request) {
		return new ChangeBookmarkAlertCommand(memberId, bookmarkId, request.enabled());
	}
}
