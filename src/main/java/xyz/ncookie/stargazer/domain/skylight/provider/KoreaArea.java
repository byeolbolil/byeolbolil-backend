package xyz.ncookie.stargazer.domain.skylight.provider;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

/**
 * 좌표가 남한 안인지. 하늘 밝기 격자는 일본 서쪽과 북한 남쪽까지 덮으므로, 국내 순위를 말해도 되는 곳을 따로 가린다.
 *
 * 경계는 Geofabrik이 OpenStreetMap 한국 추출본을 자르는 다각형이다
 * (https://download.geofabrik.de/asia/south-korea.poly, 2026-12-16에 받음). 북쪽은 휴전선과 서해의 섬을 따라가고,
 * 나머지는 둘레 바다까지 넉넉히 감싸서 바닷가와 섬이 빠지지 않는다. 대마도와 규슈는 밖이다.
 */
@Component
public class KoreaArea {

	static final String RESOURCE = "skyglow/south_korea.poly";

	// 꼭짓점마다 {경도, 위도}. 고리 하나로 되어 있다
	private final double[][] ring;

	public KoreaArea() {
		this(new ClassPathResource(RESOURCE));
	}

	KoreaArea(ClassPathResource resource) {
		List<double[]> points = new ArrayList<>();
		try (BufferedReader reader = new BufferedReader(
			new InputStreamReader(resource.getInputStream(), StandardCharsets.UTF_8))) {
			reader.readLine(); // 파일 이름
			reader.readLine(); // 고리 번호
			String line;
			while ((line = reader.readLine()) != null && !line.isBlank() && !"END".equals(line.trim())) {
				String[] parts = line.trim().split("\\s+");
				points.add(new double[] {Double.parseDouble(parts[0]), Double.parseDouble(parts[1])});
			}
		} catch (IOException e) {
			throw new UncheckedIOException("남한 경계를 읽지 못했습니다: " + resource.getPath(), e);
		}
		if (points.size() < 3) {
			throw new IllegalStateException("남한 경계의 꼭짓점이 모자랍니다: " + points.size());
		}
		this.ring = points.toArray(double[][]::new);
	}

	/** 좌표에서 동쪽으로 그은 선이 경계를 홀수 번 지나면 안이다 */
	public boolean contains(double latitude, double longitude) {
		boolean inside = false;
		for (int i = 0, j = ring.length - 1; i < ring.length; j = i++) {
			double lonA = ring[i][0];
			double latA = ring[i][1];
			double lonB = ring[j][0];
			double latB = ring[j][1];
			if ((latA > latitude) != (latB > latitude)
				&& longitude < (lonB - lonA) * (latitude - latA) / (latB - latA) + lonA) {
				inside = !inside;
			}
		}
		return inside;
	}
}
