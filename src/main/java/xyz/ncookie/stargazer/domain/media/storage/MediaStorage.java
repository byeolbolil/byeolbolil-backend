package xyz.ncookie.stargazer.domain.media.storage;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;

/**
 * 사진과 영상의 바이트가 사는 곳. 서버는 바이트를 받지 않고, 브라우저가 한 번 쓰는 주소로 바로 올린다
 * (docs/decisions.md 2026-11-29 "사진과 영상 후기").
 * 운영은 Cloudflare R2(R2MediaStorage)이고, 테스트는 메모리에 두는 가짜를 쓴다. 테스트에서 R2를 부르지 않기 위해 이 뒤에 둔다.
 */
public interface MediaStorage {

	/** 저장소가 설정돼 있는지. 꺼져 있으면 업로드 주소를 내주지 않는다 */
	boolean enabled();

	/**
	 * 한 번 쓰는 업로드 주소. 형식과 크기를 서명에 넣으므로, 브라우저는 같은 Content-Type으로 정확히 그 크기를 올려야 한다.
	 */
	PresignedUpload presignPut(String key, String contentType, long contentLength, Duration ttl);

	/** 올라간 파일의 크기와 형식. 없으면 비어 있다 */
	Optional<StoredObject> head(String key);

	/** 지운다. 없는 파일이어도 오류가 아니다 */
	void delete(String key);

	/** 누구나 읽는 공개 주소 */
	String publicUrl(String key);

	record PresignedUpload(String url, Instant expiresAt) {
	}

	record StoredObject(long size, String contentType) {
	}
}
