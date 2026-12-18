package xyz.ncookie.stargazer.support;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.zip.GZIPOutputStream;

/**
 * 테스트용 하늘 밝기 격자 파일을 만든다. 형식은 scripts/lightpollution/export_grid.py의 것과 같다.
 * 값은 round(1000 * log10(값))으로 적으므로, 500을 적으면 10^0.5 = 3.162...로 읽힌다.
 */
public final class SkyGridFiles {

	private SkyGridFiles() {
	}

	/** 모든 칸이 같은 값인 격자 */
	public static byte[] uniform(double north, double west, double step, int rows, int cols,
		short skyBrightnessLog, short nearbyRadianceLog) {
		short[] sky = new short[rows * cols];
		short[] nearby = new short[rows * cols];
		Arrays.fill(sky, skyBrightnessLog);
		Arrays.fill(nearby, nearbyRadianceLog);
		return gzip(plain(north, west, step, rows, cols, sky, nearby));
	}

	/** 두 층을 줄마다 서쪽에서 동쪽으로, 북쪽 줄부터 받은 격자 */
	public static byte[] of(double north, double west, double step, int rows, int cols, short[] skyBrightnessLog,
		short[] nearbyRadianceLog) {
		return gzip(plain(north, west, step, rows, cols, skyBrightnessLog, nearbyRadianceLog));
	}

	/** gzip으로 묶지 않은 파일 본문 */
	public static byte[] plain(double north, double west, double step, int rows, int cols, short[] skyBrightnessLog,
		short[] nearbyRadianceLog) {
		try {
			ByteArrayOutputStream bytes = new ByteArrayOutputStream();
			DataOutputStream out = new DataOutputStream(bytes);
			out.write("SKYG".getBytes(StandardCharsets.US_ASCII));
			out.writeInt(1);
			out.writeInt(rows);
			out.writeInt(cols);
			out.writeDouble(north);
			out.writeDouble(west);
			out.writeDouble(step);
			for (short value : skyBrightnessLog) {
				out.writeShort(value);
			}
			for (short value : nearbyRadianceLog) {
				out.writeShort(value);
			}
			out.flush();
			return bytes.toByteArray();
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}

	public static byte[] gzip(byte[] plain) {
		try {
			ByteArrayOutputStream bytes = new ByteArrayOutputStream();
			try (GZIPOutputStream out = new GZIPOutputStream(bytes)) {
				out.write(plain);
			}
			return bytes.toByteArray();
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}
}
