package xyz.ncookie.stargazer.domain.skylight.provider;

import java.io.IOException;
import java.net.URI;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;

import io.github.bucket4j.Bucket;
import lombok.extern.slf4j.Slf4j;
import xyz.ncookie.stargazer.domain.skylight.exception.SkyLightErrorCode;
import xyz.ncookie.stargazer.domain.skylight.exception.SkyLightException;
import xyz.ncookie.stargazer.domain.skylight.model.SkyLight;

/**
 * 세계 어디든 좌표의 하늘 밝기와 둘레의 불빛을 찾는다.
 *
 * 세계 격자는 통째로 올리면 3GB쯤이라 메모리에 둘 수 없다. scripts/lightpollution이 경위도 10도씩 자른 조각을
 * 저장소(Cloudflare R2)에 올려 두고, 물어 온 좌표의 조각만 그때 내려받아 읽는다. 조각의 파일 형식은 한국 격자와
 * 같다({@link SkyGrid}). 조각 이름은 북서쪽 모서리다. N40E120은 위도 30~40도, 경도 120~130도를 덮는다.
 */
@Slf4j
@Component
public class WorldSkyGrid {

	static final int CHUNK_DEGREES = 10;
	// 조각이 있는 위도. 가장 북쪽 조각은 N80(위도 70~80도), 가장 남쪽 조각은 S60(위도 -70~-60도)이다
	static final int NORTHERNMOST_EDGE = 80;
	static final int SOUTHERNMOST_EDGE = -70;

	// 정책: 메모리에 두는 조각 수. 근거 자료가 없다. 조각 하나는 1200 x 1200칸의 두 층(short)이라 5.8MB쯤이고,
	// 서버의 힙은 320MB다(infra/oci/deploy/docker-compose.yml). 지도에서 한 지역을 둘러보는 동안 다시 받지 않을 만큼만 둔다
	static final int MAX_CHUNKS_IN_MEMORY = 3;

	// 정책: 한꺼번에 내려받는 조각 수와 그 차례를 기다리는 시간. 근거 자료가 없다. 서로 다른 조각을 여럿이 동시에 물어도
	// 풀어 읽는 중인 조각이 힙을 채우지 않게 한다
	static final int MAX_PARALLEL_DOWNLOADS = 2;
	private static final long DOWNLOAD_WAIT_SECONDS = 15;

	private final RestTemplate restTemplate;
	private final String baseUrl;
	private final Bucket downloadBucket;
	private final Semaphore downloads = new Semaphore(MAX_PARALLEL_DOWNLOADS);

	// 가장 오래 읽지 않은 조각부터 버린다. 읽고 쓸 때 이 맵 자체로 잠근다
	private final Map<String, SkyGrid> chunks = new LinkedHashMap<>(MAX_CHUNKS_IN_MEMORY + 1, 0.75f, true) {
		@Override
		protected boolean removeEldestEntry(Map.Entry<String, SkyGrid> eldest) {
			return size() > MAX_CHUNKS_IN_MEMORY;
		}
	};
	// 같은 조각을 동시에 두 번 받지 않게 조각마다 따로 잠근다. 조각은 540개를 넘지 않는다
	private final Map<String, Object> chunkLocks = new ConcurrentHashMap<>();

	public WorldSkyGrid(
		RestTemplate restTemplate,
		@Value("${skyglow.world.base-url}") String baseUrl,
		@Qualifier("skyChunkDownloadBucket") Bucket skyChunkDownloadBucket
	) {
		this.restTemplate = restTemplate;
		this.baseUrl = baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
		this.downloadBucket = skyChunkDownloadBucket;
	}

	/**
	 * @return 조각이 없는 위도이거나 저장소에 그 조각이 없으면(바다 한가운데 등) 비어 있다
	 * @throws SkyLightException {@link SkyLightErrorCode#SKY_DATA_UNAVAILABLE}. 조각을 받지 못했거나 읽지 못했을 때,
	 *                           내려받기 상한에 걸렸을 때. 실패는 기억하지 않으므로 다음 요청이 다시 받는다
	 */
	public Optional<SkyLight> lookup(double latitude, double longitude) {
		Optional<String> name = chunkName(latitude, longitude);
		if (name.isEmpty()) {
			return Optional.empty();
		}
		// 조각 가장자리의 반 칸 안은 이웃 조각을 받지 않고 가장자리 격자점으로 당겨 읽는다.
		// 어긋나는 거리는 반 칸(1/240도, 0.5km 안쪽)을 넘지 않는다
		return chunk(name.get()).map(grid -> grid.valueAt(latitude, normalizeLongitude(longitude)));
	}

	/**
	 * 좌표가 속한 조각의 이름. 조각의 남쪽과 서쪽 경계는 그 조각에, 북쪽과 동쪽 경계는 이웃 조각에 든다.
	 *
	 * @return 조각이 없는 위도면 비어 있다
	 */
	static Optional<String> chunkName(double latitude, double longitude) {
		int north = (int) Math.floor(latitude / CHUNK_DEGREES) * CHUNK_DEGREES + CHUNK_DEGREES;
		if (north > NORTHERNMOST_EDGE || north - CHUNK_DEGREES < SOUTHERNMOST_EDGE) {
			return Optional.empty();
		}
		int west = (int) Math.floor(normalizeLongitude(longitude) / CHUNK_DEGREES) * CHUNK_DEGREES;
		return Optional.of(String.format(Locale.ROOT, "%s%02d%s%03d",
			north >= 0 ? "N" : "S", Math.abs(north), west >= 0 ? "E" : "W", Math.abs(west)));
	}

	/** 경도 180도는 -180도와 같은 자리다. 조각은 W180에서 시작하므로 그쪽으로 읽는다 */
	private static double normalizeLongitude(double longitude) {
		return longitude >= 180 ? longitude - 360 : longitude;
	}

	/** 메모리의 조각을 모두 버린다. 테스트가 쓴다 */
	public void clearCache() {
		synchronized (chunks) {
			chunks.clear();
		}
	}

	private Optional<SkyGrid> chunk(String name) {
		SkyGrid cached = cached(name);
		if (cached != null) {
			return Optional.of(cached);
		}
		synchronized (chunkLocks.computeIfAbsent(name, key -> new Object())) {
			// 기다리는 동안 다른 요청이 받아 뒀을 수 있다
			cached = cached(name);
			if (cached != null) {
				return Optional.of(cached);
			}
			Optional<SkyGrid> downloaded = download(name);
			downloaded.ifPresent(grid -> {
				synchronized (chunks) {
					chunks.put(name, grid);
				}
			});
			return downloaded;
		}
	}

	private SkyGrid cached(String name) {
		synchronized (chunks) {
			return chunks.get(name);
		}
	}

	private Optional<SkyGrid> download(String name) {
		if (!downloadBucket.tryConsume(1)) {
			log.warn("세계 하늘 밝기 조각 내려받기 상한에 걸렸습니다: {}", name);
			throw new SkyLightException(SkyLightErrorCode.SKY_DATA_UNAVAILABLE);
		}
		try {
			if (!downloads.tryAcquire(DOWNLOAD_WAIT_SECONDS, TimeUnit.SECONDS)) {
				log.warn("세계 하늘 밝기 조각을 받을 차례를 기다리다 그만뒀습니다: {}", name);
				throw new SkyLightException(SkyLightErrorCode.SKY_DATA_UNAVAILABLE);
			}
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			throw new SkyLightException(SkyLightErrorCode.SKY_DATA_UNAVAILABLE, e);
		}
		try {
			return fetch(name);
		} finally {
			downloads.release();
		}
	}

	private Optional<SkyGrid> fetch(String name) {
		String url = baseUrl + "/" + name + ".bin.gz";
		byte[] body;
		try {
			body = restTemplate.getForObject(URI.create(url), byte[].class);
		} catch (HttpClientErrorException.NotFound e) {
			return Optional.empty();
		} catch (RestClientException e) {
			log.warn("세계 하늘 밝기 조각을 받지 못했습니다: {} ({})", url, e.getMessage());
			throw new SkyLightException(SkyLightErrorCode.SKY_DATA_UNAVAILABLE, e);
		}
		if (body == null || body.length == 0) {
			log.warn("세계 하늘 밝기 조각이 비어 있습니다: {}", url);
			throw new SkyLightException(SkyLightErrorCode.SKY_DATA_UNAVAILABLE);
		}
		try {
			SkyGrid grid = SkyGrid.parse(body, url);
			log.info("세계 하늘 밝기 조각 {}을 읽었습니다({} x {} 칸).", name, grid.rows(), grid.cols());
			return Optional.of(grid);
		} catch (IOException | RuntimeException e) {
			log.warn("세계 하늘 밝기 조각을 읽지 못했습니다: {} ({})", url, e.getMessage());
			throw new SkyLightException(SkyLightErrorCode.SKY_DATA_UNAVAILABLE, e);
		}
	}
}
