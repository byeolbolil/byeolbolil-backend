package xyz.ncookie.stargazer.domain.skylight.provider;

import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.OptionalInt;
import java.util.zip.GZIPInputStream;

import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

import lombok.extern.slf4j.Slf4j;
import xyz.ncookie.stargazer.domain.skylight.model.ReachableCell;

/**
 * 격자의 칸마다 차로 닿을 수 있는지를 알려 준다. "더 어두운 가까운 곳"의 후보를 고르는 데 쓴다.
 *
 * 값은 scripts/lightpollution/access_grid.py가 OpenStreetMap의 도로, 주차장, 전망대에서 뽑은 파일에 있고, 기동할 때
 * 한 번 메모리에 올린다. 하늘 밝기 격자와 같은 칸(30초각)이고 3MB쯤이다. 파일 형식은 그 스크립트에 적혀 있다.
 * © OpenStreetMap contributors, Open Database License 1.0.
 */
@Slf4j
@Component
public class AccessGrid {

	static final String RESOURCE = "skyglow/access_korea.bin.gz";

	private static final String MAGIC = "SKYA";
	private static final int VERSION = 1;

	private static final int FLAG_SMALL_ROAD = 2;
	private static final int FLAG_PARKING = 4;
	private static final int FLAG_VIEWPOINT = 8;

	// 위도 1도의 길이(km). 칸을 훑을 범위를 잡고 가장 가까운 칸을 가리는 데만 쓴다
	private static final double KM_PER_DEGREE = 111.0;

	private final int rows;
	private final int cols;
	private final double north;
	private final double west;
	private final double step;
	// 줄마다 서쪽에서 동쪽으로, 북쪽 줄부터. flags가 0이면 후보가 아닌 칸이다
	private final byte[] flags;
	private final short[] network;
	private final byte[] offsetSouth;
	private final byte[] offsetEast;

	public AccessGrid() {
		this(new ClassPathResource(RESOURCE));
	}

	AccessGrid(ClassPathResource resource) {
		try (InputStream raw = resource.getInputStream();
			 DataInputStream in = new DataInputStream(new GZIPInputStream(raw, 1 << 16))) {
			byte[] magic = in.readNBytes(4);
			if (!MAGIC.equals(new String(magic, StandardCharsets.US_ASCII))) {
				throw new IllegalStateException("접근 격자 파일이 아닙니다: " + resource.getPath());
			}
			int version = in.readInt();
			if (version != VERSION) {
				throw new IllegalStateException("읽을 수 없는 접근 격자 파일 버전입니다: " + version);
			}
			this.rows = in.readInt();
			this.cols = in.readInt();
			this.north = in.readDouble();
			this.west = in.readDouble();
			this.step = in.readDouble();
			int cells = rows * cols;
			this.flags = in.readNBytes(cells);
			this.network = new short[cells];
			for (int i = 0; i < cells; i++) {
				network[i] = in.readShort();
			}
			this.offsetSouth = in.readNBytes(cells);
			this.offsetEast = in.readNBytes(cells);
			if (offsetEast.length != cells) {
				throw new IllegalStateException("접근 격자 파일이 중간에 끊겼습니다: " + resource.getPath());
			}
		} catch (IOException e) {
			throw new UncheckedIOException("접근 격자를 읽지 못했습니다: " + resource.getPath(), e);
		}
		log.info("접근 격자 {} x {} 칸을 읽었습니다.", rows, cols);
	}

	/**
	 * 좌표에서 가장 가까운 후보 칸이 속한 도로망. reachKm 안에 후보 칸이 없으면 비어 있다(바다 한가운데 등).
	 */
	public OptionalInt networkNear(double latitude, double longitude, double reachKm) {
		int best = -1;
		double bestDistance = Double.MAX_VALUE;
		double kmPerLonDegree = KM_PER_DEGREE * Math.cos(Math.toRadians(latitude));
		for (int index : indexesAround(latitude, longitude, reachKm)) {
			double dy = (latitudeOf(index) - latitude) * KM_PER_DEGREE;
			double dx = (longitudeOf(index) - longitude) * kmPerLonDegree;
			double distance = Math.hypot(dx, dy);
			if (distance <= reachKm && distance < bestDistance) {
				bestDistance = distance;
				best = index;
			}
		}
		return (best >= 0) ? OptionalInt.of(network[best]) : OptionalInt.empty();
	}

	/**
	 * 좌표를 가운데 둔 한 변 2 x radiusKm의 네모 안에서 그 도로망에 속한 후보 칸. 거리는 부르는 쪽이 다시 잰다.
	 */
	public List<ReachableCell> cellsAround(double latitude, double longitude, double radiusKm, int wantedNetwork) {
		List<ReachableCell> cells = new ArrayList<>();
		for (int index : indexesAround(latitude, longitude, radiusKm)) {
			if (network[index] == wantedNetwork) {
				int flag = flags[index];
				cells.add(new ReachableCell(latitudeOf(index), longitudeOf(index), wantedNetwork,
					(flag & FLAG_SMALL_ROAD) != 0, (flag & FLAG_PARKING) != 0, (flag & FLAG_VIEWPOINT) != 0));
			}
		}
		return cells;
	}

	/** 네모 안의 후보 칸 번호 */
	private int[] indexesAround(double latitude, double longitude, double radiusKm) {
		double latSpan = radiusKm / KM_PER_DEGREE;
		double lonSpan = radiusKm / (KM_PER_DEGREE * Math.cos(Math.toRadians(latitude)));
		int rowFrom = Math.max(0, (int) Math.floor((north - (latitude + latSpan)) / step));
		int rowTo = Math.min(rows - 1, (int) Math.floor((north - (latitude - latSpan)) / step));
		int colFrom = Math.max(0, (int) Math.floor((longitude - lonSpan - west) / step));
		int colTo = Math.min(cols - 1, (int) Math.floor((longitude + lonSpan - west) / step));

		int[] found = new int[Math.max(0, rowTo - rowFrom + 1) * Math.max(0, colTo - colFrom + 1)];
		int count = 0;
		for (int row = rowFrom; row <= rowTo; row++) {
			for (int col = colFrom; col <= colTo; col++) {
				int index = row * cols + col;
				if (flags[index] != 0) {
					found[count++] = index;
				}
			}
		}
		return Arrays.copyOf(found, count);
	}

	// 대표 지점은 칸 안에서 1/256 단위로 적혀 있다. 그 눈금의 가운데로 되돌리므로 원래 자리와 2m 안쪽으로 맞는다
	private double latitudeOf(int index) {
		return north - (index / cols + ((offsetSouth[index] & 0xFF) + 0.5) / 256.0) * step;
	}

	private double longitudeOf(int index) {
		return west + (index % cols + ((offsetEast[index] & 0xFF) + 0.5) / 256.0) * step;
	}
}
