package xyz.ncookie.stargazer.domain.media.domain;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Clock;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import xyz.ncookie.stargazer.domain.media.entity.MediaKind;
import xyz.ncookie.stargazer.domain.media.exception.MediaErrorCode;
import xyz.ncookie.stargazer.domain.media.exception.MediaException;

/**
 * 올릴 파일의 형식, 크기, 길이의 경계를 고정한다. 값은 모두 정책값이다(docs/decisions.md 2026-11-29 "사진과 영상 후기").
 */
class MediaDomainServiceTest {

	private static final long MB = 1024 * 1024;
	private static final long KB = 1024;

	private final MediaDomainService service = new MediaDomainService(null, null, null, null, Clock.systemUTC());

	@Nested
	@DisplayName("사진")
	class Photo {

		@Test
		@DisplayName("JPEG 3MB와 작은 사진 512KB까지 받는다")
		void acceptsAtLimit() {
			assertThatCode(() -> service.validateFile(MediaKind.PHOTO, "image/jpeg", 3 * MB, 512 * KB, null))
				.doesNotThrowAnyException();
		}

		@Test
		@DisplayName("형식 이름의 대소문자는 가리지 않는다")
		void ignoresCase() {
			assertThatCode(() -> service.validateFile(MediaKind.PHOTO, "IMAGE/JPEG", MB, KB, null))
				.doesNotThrowAnyException();
		}

		@Test
		@DisplayName("3MB를 1바이트라도 넘으면 받지 않는다")
		void rejectsOverSize() {
			assertError(() -> service.validateFile(MediaKind.PHOTO, "image/jpeg", 3 * MB + 1, KB, null),
				MediaErrorCode.MEDIA_TOO_LARGE);
		}

		@Test
		@DisplayName("작은 사진이 512KB를 넘으면 받지 않는다")
		void rejectsOverSizeThumb() {
			assertError(() -> service.validateFile(MediaKind.PHOTO, "image/jpeg", MB, 512 * KB + 1, null),
				MediaErrorCode.MEDIA_TOO_LARGE);
		}

		@Test
		@DisplayName("브라우저가 다시 저장한 JPEG만 받는다. PNG나 HEIC, 영상 형식은 안 된다")
		void rejectsOtherTypes() {
			for (String type : new String[] {"image/png", "image/heic", "video/mp4", "", null}) {
				assertError(() -> service.validateFile(MediaKind.PHOTO, type, MB, KB, null),
					MediaErrorCode.MEDIA_TYPE_UNSUPPORTED);
			}
		}
	}

	@Nested
	@DisplayName("영상")
	class Video {

		@Test
		@DisplayName("MP4와 MOV를 50MB, 30초까지 받는다. 30.5초까지는 반올림 오차로 본다")
		void acceptsAtLimit() {
			assertThatCode(() -> service.validateFile(MediaKind.VIDEO, "video/mp4", 50 * MB, 512 * KB, 30.0))
				.doesNotThrowAnyException();
			assertThatCode(() -> service.validateFile(MediaKind.VIDEO, "video/quicktime", MB, KB, 30.5))
				.doesNotThrowAnyException();
		}

		@Test
		@DisplayName("50MB를 넘으면 받지 않는다")
		void rejectsOverSize() {
			assertError(() -> service.validateFile(MediaKind.VIDEO, "video/mp4", 50 * MB + 1, KB, 10.0),
				MediaErrorCode.MEDIA_TOO_LARGE);
		}

		@Test
		@DisplayName("30.5초를 넘거나 길이를 보내지 않으면 받지 않는다")
		void rejectsTooLong() {
			assertError(() -> service.validateFile(MediaKind.VIDEO, "video/mp4", MB, KB, 30.51),
				MediaErrorCode.VIDEO_TOO_LONG);
			assertError(() -> service.validateFile(MediaKind.VIDEO, "video/mp4", MB, KB, null),
				MediaErrorCode.VIDEO_TOO_LONG);
		}

		@Test
		@DisplayName("WebM이나 사진 형식은 받지 않는다")
		void rejectsOtherTypes() {
			for (String type : new String[] {"video/webm", "image/jpeg"}) {
				assertError(() -> service.validateFile(MediaKind.VIDEO, type, MB, KB, 5.0),
					MediaErrorCode.MEDIA_TYPE_UNSUPPORTED);
			}
		}
	}

	private static void assertError(org.assertj.core.api.ThrowableAssert.ThrowingCallable call, MediaErrorCode code) {
		assertThatThrownBy(call).isInstanceOf(MediaException.class)
			.extracting(e -> ((MediaException) e).getErrorCode()).isEqualTo(code);
	}
}
