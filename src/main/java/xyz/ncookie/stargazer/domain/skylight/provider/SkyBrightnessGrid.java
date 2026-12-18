package xyz.ncookie.stargazer.domain.skylight.provider;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.Optional;

import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

import lombok.extern.slf4j.Slf4j;
import xyz.ncookie.stargazer.domain.skylight.model.SkyLight;

/**
 * 좌표로 하늘 밝기와 둘레의 불빛을 찾는다.
 *
 * 값은 scripts/lightpollution이 만든 격자 파일에 있고, 기동할 때 한 번 메모리에 올린다. 한국 둘레 30초각(약
 * 0.9km) 격자 54만 칸이고 2MB쯤이다. DB를 거치지 않으므로 적재를 기다릴 일도, 캐시할 일도 없다.
 * 파일 형식은 scripts/lightpollution/export_grid.py에 적혀 있다.
 */
@Slf4j
@Component
public class SkyBrightnessGrid {

	static final String RESOURCE = "skyglow/skyglow_korea.bin.gz";

	private final SkyGrid grid;

	public SkyBrightnessGrid() {
		this(new ClassPathResource(RESOURCE));
	}

	SkyBrightnessGrid(ClassPathResource resource) {
		try (InputStream raw = resource.getInputStream()) {
			this.grid = SkyGrid.read(raw, resource.getPath());
		} catch (IOException e) {
			throw new UncheckedIOException("하늘 밝기 격자를 읽지 못했습니다: " + resource.getPath(), e);
		}
		log.info("하늘 밝기 격자 {} x {} 칸을 읽었습니다.", grid.rows(), grid.cols());
	}

	/** 칸의 중심을 격자점으로 보고, 격자점이 이루는 범위 안에 있으면 참이다. 경계도 안이다 */
	public boolean covers(double latitude, double longitude) {
		return grid.covers(latitude, longitude);
	}

	/**
	 * @return 격자 밖의 좌표면 비어 있다
	 */
	public Optional<SkyLight> lookup(double latitude, double longitude) {
		if (!covers(latitude, longitude)) {
			return Optional.empty();
		}
		// 둘레 네 점 사이를 보간한다
		return Optional.of(grid.valueAt(latitude, longitude));
	}
}
