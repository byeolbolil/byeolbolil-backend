package xyz.ncookie.stargazer.support;

import java.time.Clock;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

import xyz.ncookie.stargazer.domain.media.storage.MediaStorage;

/**
 * 메모리에 두는 사진 저장소. 테스트에서 R2를 부르지 않게 MediaStorage를 대신한다.
 * 브라우저가 업로드 주소로 올리는 일은 {@link #put}으로 흉내 낸다.
 */
public class FakeMediaStorage implements MediaStorage {

	public static final String UPLOAD_BASE = "https://upload.fake-r2.test/";
	public static final String PUBLIC_BASE = "https://img.test";

	private final Clock clock;
	private final Map<String, StoredObject> objects = new ConcurrentHashMap<>();
	private final List<String> deleted = new ArrayList<>();
	private volatile boolean enabled = true;

	public FakeMediaStorage(Clock clock) {
		this.clock = clock;
	}

	@Override
	public boolean enabled() {
		return enabled;
	}

	@Override
	public PresignedUpload presignPut(String key, String contentType, long contentLength, Duration ttl) {
		return new PresignedUpload(UPLOAD_BASE + key + "?type=" + contentType + "&length=" + contentLength,
			clock.instant().plus(ttl));
	}

	@Override
	public Optional<StoredObject> head(String key) {
		return Optional.ofNullable(objects.get(key));
	}

	@Override
	public synchronized void delete(String key) {
		objects.remove(key);
		deleted.add(key);
	}

	@Override
	public String publicUrl(String key) {
		return PUBLIC_BASE + "/" + key;
	}

	/** 업로드 주소에 PUT 한 것처럼 둔다 */
	public void put(String key, long size, String contentType) {
		objects.put(key, new StoredObject(size, contentType));
	}

	/** 업로드 주소에서 열쇠를 꺼낸다 */
	public static String keyOf(String uploadUrl) {
		return uploadUrl.substring(UPLOAD_BASE.length(), uploadUrl.indexOf('?'));
	}

	public boolean contains(String key) {
		return objects.containsKey(key);
	}

	public synchronized List<String> deletedKeys() {
		return List.copyOf(deleted);
	}

	public void setEnabled(boolean enabled) {
		this.enabled = enabled;
	}

	public synchronized void reset() {
		objects.clear();
		deleted.clear();
		enabled = true;
	}
}
