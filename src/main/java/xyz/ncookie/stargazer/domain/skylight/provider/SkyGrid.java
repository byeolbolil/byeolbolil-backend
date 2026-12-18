package xyz.ncookie.stargazer.domain.skylight.provider;

import java.io.ByteArrayInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.zip.GZIPInputStream;

import xyz.ncookie.stargazer.domain.skylight.model.SkyLight;

/**
 * 하늘 밝기 격자 파일 한 벌을 읽어 둔 것. 한국 격자({@link SkyBrightnessGrid})와 세계 조각({@link WorldSkyGrid})이
 * 같은 형식을 쓴다. 형식은 scripts/lightpollution/export_grid.py의 머리말에 적혀 있다.
 */
final class SkyGrid {

	private static final String MAGIC = "SKYG";
	private static final int VERSION = 1;

	private final int rows;
	private final int cols;
	private final double north;
	private final double west;
	private final double step;
	// round(1000 * log10(값))으로 적힌 두 층. 줄마다 서쪽에서 동쪽으로, 북쪽 줄부터
	private final short[] skyBrightness;
	private final short[] nearbyRadiance;

	private SkyGrid(int rows, int cols, double north, double west, double step, short[] skyBrightness,
		short[] nearbyRadiance) {
		this.rows = rows;
		this.cols = cols;
		this.north = north;
		this.west = west;
		this.step = step;
		this.skyBrightness = skyBrightness;
		this.nearbyRadiance = nearbyRadiance;
	}

	/**
	 * gzip으로 묶인 격자 파일을 읽는다. 스트림은 닫지 않는다.
	 *
	 * @param source 오류 문구에 넣을 이름
	 * @throws IllegalStateException 격자 파일이 아니거나 읽을 수 없는 버전일 때
	 */
	static SkyGrid read(InputStream raw, String source) throws IOException {
		return readBody(new DataInputStream(new GZIPInputStream(raw, 1 << 16)), source);
	}

	/**
	 * 내려받은 파일을 읽는다. 보통은 gzip 파일 그대로지만, 중간에서 gzip을 풀어 보내도 읽을 수 있게 첫 두 바이트로 가린다.
	 */
	static SkyGrid parse(byte[] bytes, String source) throws IOException {
		boolean gzipped = bytes.length >= 2 && (bytes[0] & 0xff) == 0x1f && (bytes[1] & 0xff) == 0x8b;
		InputStream in = new ByteArrayInputStream(bytes);
		return gzipped ? read(in, source) : readBody(new DataInputStream(in), source);
	}

	private static SkyGrid readBody(DataInputStream in, String source) throws IOException {
		byte[] magic = in.readNBytes(4);
		if (!MAGIC.equals(new String(magic, StandardCharsets.US_ASCII))) {
			throw new IllegalStateException("하늘 밝기 격자 파일이 아닙니다: " + source);
		}
		int version = in.readInt();
		if (version != VERSION) {
			throw new IllegalStateException("읽을 수 없는 격자 파일 버전입니다: " + version);
		}
		int rows = in.readInt();
		int cols = in.readInt();
		if (rows < 2 || cols < 2) {
			throw new IllegalStateException("격자가 너무 작습니다: " + rows + " x " + cols);
		}
		double north = in.readDouble();
		double west = in.readDouble();
		double step = in.readDouble();
		short[] skyBrightness = readLayer(in, rows * cols);
		short[] nearbyRadiance = readLayer(in, rows * cols);
		return new SkyGrid(rows, cols, north, west, step, skyBrightness, nearbyRadiance);
	}

	private static short[] readLayer(DataInputStream in, int length) throws IOException {
		// 값을 하나씩 읽으면 압축을 푸는 스트림을 값마다 두 번 부르게 되어 조각 하나에 몇 초가 걸린다. 덩어리로 읽는다
		short[] layer = new short[length];
		byte[] block = new byte[1 << 16];
		int done = 0;
		while (done < length) {
			int count = Math.min(length - done, block.length / Short.BYTES);
			in.readFully(block, 0, count * Short.BYTES);
			ByteBuffer.wrap(block, 0, count * Short.BYTES).asShortBuffer().get(layer, done, count);
			done += count;
		}
		return layer;
	}

	int rows() {
		return rows;
	}

	int cols() {
		return cols;
	}

	/** 칸의 중심을 격자점으로 보고, 격자점이 이루는 범위 안에 있으면 참이다. 경계도 안이다 */
	boolean covers(double latitude, double longitude) {
		double y = (north - latitude) / step - 0.5;
		double x = (longitude - west) / step - 0.5;
		return y >= 0 && x >= 0 && y <= rows - 1 && x <= cols - 1;
	}

	/**
	 * 둘레 네 격자점 사이를 보간한 값. 격자점이 이루는 범위 밖이면 가장 가까운 가장자리로 당겨서 읽으므로
	 * {@link #covers}가 참인 좌표에서는 당기는 일이 없다.
	 */
	SkyLight valueAt(double latitude, double longitude) {
		double y = clamp((north - latitude) / step - 0.5, rows - 1);
		double x = clamp((longitude - west) / step - 0.5, cols - 1);
		int row = Math.min((int) y, rows - 2);
		int col = Math.min((int) x, cols - 2);
		double fy = y - row;
		double fx = x - col;

		return new SkyLight(
			interpolate(skyBrightness, row, col, fy, fx),
			interpolate(nearbyRadiance, row, col, fy, fx));
	}

	private static double clamp(double value, double max) {
		return Math.max(0, Math.min(value, max));
	}

	/** 로그값을 쌍선형으로 보간한 뒤 원래 값으로 되돌린다 */
	private double interpolate(short[] layer, int row, int col, double fy, double fx) {
		int index = row * cols + col;
		double top = layer[index] * (1 - fx) + layer[index + 1] * fx;
		double bottom = layer[index + cols] * (1 - fx) + layer[index + cols + 1] * fx;
		return Math.pow(10, (top * (1 - fy) + bottom * fy) / 1000.0);
	}
}
