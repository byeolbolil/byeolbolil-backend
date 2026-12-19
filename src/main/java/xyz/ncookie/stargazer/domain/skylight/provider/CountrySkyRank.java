package xyz.ncookie.stargazer.domain.skylight.provider;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.zip.GZIPInputStream;

import org.locationtech.jts.geom.Coordinate;
import org.locationtech.jts.geom.Envelope;
import org.locationtech.jts.geom.Geometry;
import org.locationtech.jts.geom.GeometryFactory;
import org.locationtech.jts.geom.Point;
import org.locationtech.jts.geom.Polygon;
import org.locationtech.jts.geom.Polygonal;
import org.locationtech.jts.geom.PrecisionModel;
import org.locationtech.jts.geom.impl.PackedCoordinateSequenceFactory;
import org.locationtech.jts.geom.prep.PreparedGeometry;
import org.locationtech.jts.geom.prep.PreparedGeometryFactory;
import org.locationtech.jts.index.strtree.STRtree;
import org.locationtech.jts.io.ParseException;
import org.locationtech.jts.io.WKTReader;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

import xyz.ncookie.stargazer.domain.skylight.model.CountryRank;

/**
 * 하늘 밝기가 그 나라 땅에서 몇 번째로 어두운 편인지. 한국 밖의 자리에 "일본 상위 12%"처럼 말하려고 둔다.
 *
 * 표는 scripts/lightpollution/country_rank.py가 세계 하늘 밝기 조각과 Natural Earth 1:50m 나라 경계로 만든다.
 * 나라마다 땅을 하늘이 어두운 순서로 백 칸으로 나눈 상한과 그 경계(WKT)가 한 줄씩 들어 있다. 좌표가 어느 나라인지도
 * 표를 만든 경계와 같은 경계로 가리므로, 순위와 나라 판정이 어긋나지 않는다.
 *
 * 남한은 {@link KoreaSkyRank}의 표를 쓴다. 이 표의 한국 줄은 고도 자료로 땅을 가리지 않은 것이라 쓰지 않는다.
 */
@Component
public class CountrySkyRank {

	static final String RESOURCE = "skyglow/country_rank.tsv.gz";
	private static final int SIZE = 100;

	// 정책: 어느 나라 경계 안에도 들지 않는 좌표를 이 거리(도) 안의 가장 가까운 나라로 본다. 근거 자료가 없다.
	// 1:50m 경계는 해안선이 1km쯤 단순해져 있어서 실제 바닷가의 자리가 경계 밖에 떨어지곤 한다. 그런 자리를 살리되
	// 먼바다는 답이 없게 하는 값으로, 0.03도는 위도 방향으로 약 3km다.
	static final double SHORE_TOLERANCE_DEG = 0.03;

	private final GeometryFactory geometryFactory;
	/** 나라 경계의 다각형 하나하나를 범위로 찾는 색인. 항목은 {@link Part}다 */
	private final STRtree index = new STRtree();
	private final int countryCount;

	/** 한 나라의 순위표 */
	private record Country(String code, String name, double[] upperBounds) {
	}

	/** 나라 경계의 다각형 하나. 섬이 많은 나라는 여러 조각으로 나뉘어 들어간다 */
	private record Part(Country country, PreparedGeometry shape) {
	}

	public CountrySkyRank() {
		this(new ClassPathResource(RESOURCE));
	}

	CountrySkyRank(ClassPathResource resource) {
		// 좌표를 double 배열 하나에 담아 꼭짓점마다 객체를 만들지 않는다. 경계 전체가 수십만 꼭짓점이다
		this.geometryFactory = new GeometryFactory(new PrecisionModel(), 4326,
			PackedCoordinateSequenceFactory.DOUBLE_FACTORY);
		WKTReader wktReader = new WKTReader(geometryFactory);
		Set<String> codes = new HashSet<>();
		int lineNumber = 0;
		try (BufferedReader reader = new BufferedReader(new InputStreamReader(
			new GZIPInputStream(resource.getInputStream()), StandardCharsets.UTF_8))) {
			String line;
			while ((line = reader.readLine()) != null) {
				lineNumber++;
				if (line.isBlank() || line.startsWith("#")) {
					continue;
				}
				// 경계를 다각형으로 바꾼 뒤에는 WKT 문자열을 붙잡아 두지 않는다
				parse(line, lineNumber, wktReader, codes);
			}
		} catch (IOException e) {
			throw new UncheckedIOException("나라별 하늘 밝기 순위표를 읽지 못했습니다: " + resource.getPath(), e);
		}
		if (codes.isEmpty()) {
			throw new IllegalStateException("나라별 하늘 밝기 순위표에 나라가 없습니다: " + resource.getPath());
		}
		this.countryCount = codes.size();
		index.build();
	}

	private void parse(String line, int lineNumber, WKTReader wktReader, Set<String> codes) {
		String[] fields = line.split("\t", -1);
		if (fields.length != 4) {
			throw malformed(lineNumber, "칸이 4개가 아닙니다: " + fields.length);
		}
		String code = fields[0].trim();
		String name = fields[1].trim();
		if (code.isEmpty() || name.isEmpty()) {
			throw malformed(lineNumber, "코드나 이름이 비어 있습니다");
		}
		if (!codes.add(code)) {
			throw malformed(lineNumber, "같은 코드가 두 번 나옵니다: " + code);
		}
		Country country = new Country(code, name, bounds(fields[2], lineNumber));

		Geometry border;
		try {
			border = wktReader.read(fields[3]);
		} catch (ParseException e) {
			throw new IllegalStateException(message(lineNumber, code + "의 경계를 읽지 못했습니다"), e);
		}
		if (border.isEmpty() || !(border instanceof Polygonal)) {
			throw malformed(lineNumber, code + "의 경계가 다각형이 아닙니다: " + border.getGeometryType());
		}
		for (int i = 0; i < border.getNumGeometries(); i++) {
			Polygon polygon = (Polygon) border.getGeometryN(i);
			index.insert(polygon.getEnvelopeInternal(), new Part(country, PreparedGeometryFactory.prepare(polygon)));
		}
	}

	private static double[] bounds(String field, int lineNumber) {
		String[] values = field.split(",");
		if (values.length != SIZE) {
			throw malformed(lineNumber, "상한이 " + SIZE + "개가 아닙니다: " + values.length);
		}
		double[] bounds = new double[SIZE];
		for (int k = 0; k < SIZE; k++) {
			try {
				bounds[k] = Double.parseDouble(values[k].trim());
			} catch (NumberFormatException e) {
				throw malformed(lineNumber, "상한이 수가 아닙니다: " + values[k]);
			}
			if (k > 0 && bounds[k] < bounds[k - 1]) {
				throw malformed(lineNumber, "상한이 줄어듭니다: " + (k + 1) + "번째 칸");
			}
		}
		return bounds;
	}

	private static IllegalStateException malformed(int lineNumber, String reason) {
		return new IllegalStateException(message(lineNumber, reason));
	}

	private static String message(int lineNumber, String reason) {
		return "나라별 하늘 밝기 순위표 " + lineNumber + "번째 줄이 잘못됐습니다. " + reason;
	}

	/** 읽은 나라 수 */
	public int countryCount() {
		return countryCount;
	}

	/**
	 * 좌표가 속한 나라와 그 나라 땅에서의 순위. 경계 안에 들지 않으면 {@link #SHORE_TOLERANCE_DEG} 안의 가장 가까운 나라를 쓴다.
	 *
	 * @return 바다 한가운데, 남극, 땅이 좁아 표에서 빠진 나라면 비어 있다
	 */
	public Optional<CountryRank> find(double lat, double lon, double skyBrightness) {
		return countryAt(lat, lon)
			.map(country -> new CountryRank(country.code(), country.name(), rankOf(country.upperBounds(), skyBrightness)));
	}

	private Optional<Country> countryAt(double lat, double lon) {
		Point point = geometryFactory.createPoint(new Coordinate(lon, lat));
		for (Object item : index.query(point.getEnvelopeInternal())) {
			Part part = (Part) item;
			if (part.shape().intersects(point)) {
				return Optional.of(part.country());
			}
		}
		Envelope near = new Envelope(point.getCoordinate());
		near.expandBy(SHORE_TOLERANCE_DEG);
		Country nearest = null;
		double nearestDistance = SHORE_TOLERANCE_DEG;
		for (Object item : index.query(near)) {
			Part part = (Part) item;
			double distance = part.shape().getGeometry().distance(point);
			if (distance <= nearestDistance) {
				nearest = part.country();
				nearestDistance = distance;
			}
		}
		return Optional.ofNullable(nearest);
	}

	/**
	 * {@link KoreaSkyRank#rankOf}와 같은 규칙이다. 값이 들어가는 첫 칸이 순위이고, 모든 상한보다 밝으면 100이다.
	 * 상한이 자료의 바닥값(0.001)으로 여러 칸 같은 나라는 그 값 이하의 땅이 모두 1이 된다.
	 */
	static int rankOf(double[] upperBounds, double skyBrightness) {
		for (int k = 0; k < SIZE; k++) {
			if (skyBrightness <= upperBounds[k]) {
				return k + 1;
			}
		}
		return SIZE;
	}
}
