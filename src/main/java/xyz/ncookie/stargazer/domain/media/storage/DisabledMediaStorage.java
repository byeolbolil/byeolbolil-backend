package xyz.ncookie.stargazer.domain.media.storage;

import java.time.Duration;
import java.util.Optional;

/**
 * R2 설정이 비어 있을 때(로컬 개발) 쓰는 저장소. 업로드 주소를 내주지 않고, 지우기는 아무것도 하지 않는다.
 * 이미 붙은 사진은 공개 주소만 만들어 보여 준다.
 */
public class DisabledMediaStorage implements MediaStorage {

	private final String publicBaseUrl;

	public DisabledMediaStorage(String publicBaseUrl) {
		this.publicBaseUrl = publicBaseUrl == null ? "" : publicBaseUrl;
	}

	@Override
	public boolean enabled() {
		return false;
	}

	@Override
	public PresignedUpload presignPut(String key, String contentType, long contentLength, Duration ttl) {
		throw new IllegalStateException("사진 저장소가 꺼져 있다");
	}

	@Override
	public Optional<StoredObject> head(String key) {
		return Optional.empty();
	}

	@Override
	public void delete(String key) {
	}

	@Override
	public String publicUrl(String key) {
		return publicBaseUrl + "/" + key;
	}
}
