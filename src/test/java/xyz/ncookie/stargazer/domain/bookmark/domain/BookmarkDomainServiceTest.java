package xyz.ncookie.stargazer.domain.bookmark.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;

import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import xyz.ncookie.stargazer.domain.bookmark.entity.Bookmark;
import xyz.ncookie.stargazer.domain.bookmark.entity.BookmarkType;
import xyz.ncookie.stargazer.domain.bookmark.exception.BookmarkErrorCode;
import xyz.ncookie.stargazer.domain.bookmark.exception.BookmarkException;
import xyz.ncookie.stargazer.domain.bookmark.repository.BookmarkRepository;

/**
 * 직접 찍은(CUSTOM) 북마크의 중복 판정. 같은 회원의 CUSTOM 북마크가 50m 안에 있으면 같은 곳으로 본다.
 * 위도 1도는 약 111,195m(지구 반지름 6371km)이므로 0.00044도는 약 48.9m, 0.00046도는 약 51.1m다.
 */
class BookmarkDomainServiceTest {

	private static final long MEMBER_ID = 1L;
	private static final double LAT = 36.0905;
	private static final double LON = 127.4633;

	private final BookmarkRepository repository = mock(BookmarkRepository.class);
	private final BookmarkDomainService service = new BookmarkDomainService(repository);

	@Test
	@DisplayName("50m 기준값이 바뀌면 이 테스트와 docs/decisions.md를 같이 고친다")
	void radius() {
		assertThat(BookmarkDomainService.CUSTOM_DUPLICATE_RADIUS_METERS).isEqualTo(50.0);
	}

	@Test
	@DisplayName("CUSTOM 북마크가 없으면 통과한다")
	void none() {
		given(repository.findAllByMember_IdAndType(MEMBER_ID, BookmarkType.CUSTOM)).willReturn(List.of());

		assertThatCode(() -> service.validateNoNearbyCustom(MEMBER_ID, LAT, LON)).doesNotThrowAnyException();
	}

	@Test
	@DisplayName("같은 좌표면 409다")
	void sameCoordinate() {
		given(repository.findAllByMember_IdAndType(MEMBER_ID, BookmarkType.CUSTOM)).willReturn(List.of(custom(LAT, LON)));

		assertAlreadyBookmarked(LAT, LON);
	}

	@Test
	@DisplayName("약 48.9m 떨어진 곳은 같은 곳으로 보고 409다")
	void justInside() {
		given(repository.findAllByMember_IdAndType(MEMBER_ID, BookmarkType.CUSTOM)).willReturn(List.of(custom(LAT, LON)));

		assertAlreadyBookmarked(LAT + 0.00044, LON);
	}

	@Test
	@DisplayName("약 51.1m 떨어진 곳은 다른 곳이라 통과한다")
	void justOutside() {
		given(repository.findAllByMember_IdAndType(MEMBER_ID, BookmarkType.CUSTOM)).willReturn(List.of(custom(LAT, LON)));

		assertThatCode(() -> service.validateNoNearbyCustom(MEMBER_ID, LAT + 0.00046, LON)).doesNotThrowAnyException();
	}

	@Test
	@DisplayName("여러 개 중 하나라도 가까우면 409다")
	void anyOfMany() {
		given(repository.findAllByMember_IdAndType(MEMBER_ID, BookmarkType.CUSTOM))
			.willReturn(List.of(custom(37.55, 126.91), custom(LAT, LON + 0.0003)));

		assertAlreadyBookmarked(LAT, LON);
	}

	@Test
	@DisplayName("거리는 대권 거리다. 위도 0.001도는 약 111.2m다")
	void distance() {
		Bookmark bookmark = custom(LAT, LON);

		assertThat(bookmark.isWithin(LAT + 0.001, LON, 111.0)).isFalse();
		assertThat(bookmark.isWithin(LAT + 0.001, LON, 111.4)).isTrue();
		// 경도 0.001도는 위도 36도에서 약 90m다(111.2m × cos 36°)
		assertThat(bookmark.isWithin(LAT, LON + 0.001, 89.0)).isFalse();
		assertThat(bookmark.isWithin(LAT, LON + 0.001, 90.5)).isTrue();
	}

	private void assertAlreadyBookmarked(double lat, double lon) {
		assertThatThrownBy(() -> service.validateNoNearbyCustom(MEMBER_ID, lat, lon))
			.isInstanceOf(BookmarkException.class)
			.extracting(e -> ((BookmarkException) e).getErrorCode())
			.isEqualTo(BookmarkErrorCode.ALREADY_BOOKMARKED);
	}

	private static Bookmark custom(double lat, double lon) {
		return Bookmark.builder()
			.type(BookmarkType.CUSTOM)
			.customName("직접 찍은 곳")
			.latitude(lat)
			.longitude(lon)
			.address("어딘가")
			.build();
	}
}
