package xyz.ncookie.stargazer.domain.skylight.provider;

import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Optional;
import java.util.zip.GZIPInputStream;

import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

import lombok.extern.slf4j.Slf4j;
import xyz.ncookie.stargazer.domain.skylight.model.LightsInView;

/**
 * 좌표가 든 칸에서 지형 너머로 직접 보이는 먼 불빛. 지도에서 누른 자리의 카드에 보여 주기만 하고 밤 평가에는 쓰지 않는다.
 *
 * 값은 scripts/lightpollution/lights_grid.py와 export_lights.py가 만든 파일에 있고, 기동할 때 한 번 메모리에 올린다.
 * 한국 둘레 10초각(약 300m) 격자 548만 칸(그중 땅 133만 칸)에 두 값(중앙값, 최댓값)을 1바이트씩 담아 11MB쯤이다. 바다, 남한 밖, 독도는 값이 없다.
 * 파일 형식은 export_lights.py에 적혀 있다.
 */
@Slf4j
@Component
public class LightsGrid {

	static final String RESOURCE = "skyglow/lights_korea.bin.gz";

	private static final String MAGIC = "SKYL";
	private static final int VERSION = 1;
	private static final int LAYERS = 2;
	private static final int NO_VALUE = 255;

	private final int rows;
	private final int cols;
	private final double north;
	private final double west;
	private final double step;
	// 코드마다 되돌린 값. 코드 칸의 가운데 값이다
	private final double[] decoded = new double[NO_VALUE];
	// 줄마다 서쪽에서 동쪽으로, 북쪽 줄부터
	private final byte[] median;
	private final byte[] max;

	public LightsGrid() {
		this(open(), RESOURCE);
	}

	LightsGrid(InputStream raw, String name) {
		try (raw; DataInputStream in = new DataInputStream(new GZIPInputStream(raw, 1 << 16))) {
			byte[] magic = in.readNBytes(4);
			if (!MAGIC.equals(new String(magic, StandardCharsets.US_ASCII))) {
				throw new IllegalStateException("직접 보이는 불빛 격자 파일이 아닙니다: " + name);
			}
			int version = in.readInt();
			if (version != VERSION) {
				throw new IllegalStateException("읽을 수 없는 직접 보이는 불빛 격자 파일 버전입니다: " + version);
			}
			this.rows = in.readInt();
			this.cols = in.readInt();
			int layers = in.readInt();
			if (layers != LAYERS) {
				throw new IllegalStateException("직접 보이는 불빛 격자의 층 수가 다릅니다: " + layers);
			}
			this.north = in.readDouble();
			this.west = in.readDouble();
			this.step = in.readDouble();
			double origin = in.readDouble();
			double width = in.readDouble();
			for (int code = 0; code < NO_VALUE; code++) {
				decoded[code] = Math.pow(10, origin + (code + 0.5) * width);
			}
			int cells = rows * cols;
			this.median = in.readNBytes(cells);
			this.max = in.readNBytes(cells);
			if (max.length != cells) {
				throw new IllegalStateException("직접 보이는 불빛 격자 파일이 중간에 끊겼습니다: " + name);
			}
		} catch (IOException e) {
			throw new UncheckedIOException("직접 보이는 불빛 격자를 읽지 못했습니다: " + name, e);
		}
		log.info("직접 보이는 불빛 격자 {} x {} 칸을 읽었습니다.", rows, cols);
	}

	private static InputStream open() {
		try {
			return new ClassPathResource(RESOURCE).getInputStream();
		} catch (IOException e) {
			throw new UncheckedIOException("직접 보이는 불빛 격자를 찾지 못했습니다: " + RESOURCE, e);
		}
	}

	/**
	 * 좌표가 든 칸의 값. 칸 사이를 보간하지 않는다. 칸 안의 값이 몇십 m만 옮겨도 크게 달라서 보간이 뜻이 없다.
	 *
	 * @return 격자 밖이거나 값이 없는 칸(바다, 남한 밖)이면 비어 있다
	 */
	public Optional<LightsInView> lookup(double latitude, double longitude) {
		double row = Math.floor((north - latitude) / step);
		double col = Math.floor((longitude - west) / step);
		if (!(row >= 0 && row < rows && col >= 0 && col < cols)) {
			return Optional.empty();
		}
		int index = (int) row * cols + (int) col;
		int medianCode = median[index] & 0xFF;
		int maxCode = max[index] & 0xFF;
		if (medianCode == NO_VALUE || maxCode == NO_VALUE) {
			return Optional.empty();
		}
		return Optional.of(new LightsInView(decoded[medianCode], decoded[maxCode]));
	}
}
