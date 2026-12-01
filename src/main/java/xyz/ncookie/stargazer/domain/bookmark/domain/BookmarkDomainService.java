package xyz.ncookie.stargazer.domain.bookmark.domain;

import java.util.List;

import org.springframework.stereotype.Service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import xyz.ncookie.stargazer.domain.bookmark.entity.Bookmark;
import xyz.ncookie.stargazer.domain.bookmark.entity.BookmarkType;
import xyz.ncookie.stargazer.domain.bookmark.exception.BookmarkErrorCode;
import xyz.ncookie.stargazer.domain.bookmark.exception.BookmarkException;
import xyz.ncookie.stargazer.domain.bookmark.repository.BookmarkRepository;

@Service
@Slf4j
@RequiredArgsConstructor
public class BookmarkDomainService {

	// 정책: 같은 회원의 CUSTOM 북마크가 이 거리 안에 있으면 같은 곳으로 보고 다시 저장하지 않는다. 근거 자료는 없다.
	// 같은 검색 결과를 다시 고르면 좌표가 똑같고, Photon과 카카오가 한 장소를 수십 미터 떨어뜨려 주는 경우까지 덮는 값이다.
	// docs/decisions.md 2026-11-30 "직접 찍은 북마크는 50m 안에서 한 번만 저장한다"
	public static final double CUSTOM_DUPLICATE_RADIUS_METERS = 50.0;

	private final BookmarkRepository bookmarkRepository;

	public Bookmark findById(Long bookmarkId) {

		return bookmarkRepository.findById(bookmarkId)
			.orElseThrow(() -> new BookmarkException(BookmarkErrorCode.BOOKMARK_NOT_FOUND, bookmarkId.toString()));
	}

	public List<Bookmark> findAllByMemberId(Long memberId) {
		return bookmarkRepository.findAllByMember_Id(memberId);
	}

	public void validateOwner(Long memberId, Bookmark bookmark) {

		if (!bookmark.isOwner(memberId)) {
			throw new BookmarkException(BookmarkErrorCode.BOOKMARK_FORBIDDEN);
		}
	}

	/**
	 * 회원이 이미 이 좌표 근처(CUSTOM_DUPLICATE_RADIUS_METERS 안)에 CUSTOM 북마크를 갖고 있으면 409로 막는다.
	 * 동시에 온 요청끼리 서로를 못 보는 일은 호출하는 쪽이 회원 줄을 잠가서 막는다.
	 */
	public void validateNoNearbyCustom(Long memberId, double latitude, double longitude) {
		boolean exists = bookmarkRepository.findAllByMember_IdAndType(memberId, BookmarkType.CUSTOM).stream()
			.anyMatch(bookmark -> bookmark.isWithin(latitude, longitude, CUSTOM_DUPLICATE_RADIUS_METERS));
		if (exists) {
			throw new BookmarkException(BookmarkErrorCode.ALREADY_BOOKMARKED,
				"CUSTOM lat=" + latitude + ", lon=" + longitude);
		}
	}

	public void updateBookmark(Bookmark bookmark, String name, String memo) {
		bookmark.updateBookmark(name, memo);
	}

	public void changeAlert(Bookmark bookmark, boolean enabled) {
		bookmark.changeAlert(enabled);
	}

	/** 좋은 밤 알림에서 평가할 장소. 알림을 꺼 둔 곳은 뺀다 */
	public List<Bookmark> findAlertTargets(Long memberId) {
		return bookmarkRepository.findAllByMember_IdAndAlertEnabledTrue(memberId);
	}

	public void deleteBookmark(Bookmark bookmark) {
		bookmarkRepository.delete(bookmark);
	}

	/** 탈퇴하는 회원의 북마크. 북마크가 회원을 가리키므로 회원보다 먼저 지운다 */
	public void deleteAllByMemberId(Long memberId) {
		bookmarkRepository.deleteAllByMember_Id(memberId);
	}
}
