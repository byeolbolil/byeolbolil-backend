package xyz.ncookie.stargazer.global.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import xyz.ncookie.stargazer.domain.media.storage.MediaStorage.PresignedUpload;
import xyz.ncookie.stargazer.domain.media.storage.R2MediaStorage;

/**
 * R2에 보낼 업로드 주소의 모양을 고정한다. 서명은 로컬에서 계산하므로 네트워크를 부르지 않는다.
 * 브라우저는 Content-Type 하나만 붙여 PUT 하고(버킷 CORS가 그것만 허용한다), 주소에 체크섬을 요구하는 값이 끼면
 * 브라우저가 맞출 수 없어 올리기가 실패한다.
 */
class R2MediaStorageTest {

	private static final String ENDPOINT = "https://account-id.r2.cloudflarestorage.com";
	private static final Instant NOW = Instant.parse("2026-11-28T12:00:00Z");

	private final R2MediaStorage storage = new R2MediaStorage(
		MediaStorageConfig.r2Client(ENDPOINT, "key-id", "secret"),
		MediaStorageConfig.r2Presigner(ENDPOINT, "key-id", "secret"),
		"byeolbolil-media", "https://img.byeolbolil.com/", Clock.fixed(NOW, ZoneOffset.UTC));

	@Test
	@DisplayName("버킷을 경로로 부르고, 형식과 크기를 서명에 넣는다. 체크섬은 요구하지 않는다")
	void presignsPathStylePut() {
		PresignedUpload upload = storage.presignPut("reports/12/abc.jpg", "image/jpeg", 1843200, Duration.ofMinutes(15));

		URI uri = URI.create(upload.url());
		assertThat(uri.getHost()).isEqualTo("account-id.r2.cloudflarestorage.com");
		assertThat(uri.getPath()).isEqualTo("/byeolbolil-media/reports/12/abc.jpg");

		String query = URLDecoder.decode(uri.getRawQuery(), StandardCharsets.UTF_8);
		assertThat(query).contains("X-Amz-Expires=900");
		assertThat(query).contains("/auto/s3/aws4_request");
		assertThat(query).containsPattern("X-Amz-SignedHeaders=[^&]*content-type");
		assertThat(query).containsPattern("X-Amz-SignedHeaders=[^&]*content-length");
		assertThat(query.toLowerCase()).doesNotContain("checksum");
		assertThat(upload.expiresAt()).isEqualTo(NOW.plus(Duration.ofMinutes(15)));
	}

	@Test
	@DisplayName("공개 주소는 연결한 도메인 뒤에 열쇠를 붙인다. 끝의 빗금은 하나로 줄인다")
	void publicUrl() {
		assertThat(storage.publicUrl("reports/12/abc-s.jpg"))
			.isEqualTo("https://img.byeolbolil.com/reports/12/abc-s.jpg");
	}
}
