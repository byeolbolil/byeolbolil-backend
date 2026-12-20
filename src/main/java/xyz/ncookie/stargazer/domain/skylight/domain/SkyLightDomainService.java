package xyz.ncookie.stargazer.domain.skylight.domain;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.function.Predicate;

import org.springframework.stereotype.Service;

import lombok.RequiredArgsConstructor;
import xyz.ncookie.stargazer.domain.skylight.exception.SkyLightErrorCode;
import xyz.ncookie.stargazer.domain.skylight.exception.SkyLightException;
import xyz.ncookie.stargazer.domain.skylight.model.CountryRank;
import xyz.ncookie.stargazer.domain.skylight.model.DarkerPlace;
import xyz.ncookie.stargazer.domain.skylight.model.LightsInView;
import xyz.ncookie.stargazer.domain.skylight.model.ReachableCell;
import xyz.ncookie.stargazer.domain.skylight.model.SkyLight;
import xyz.ncookie.stargazer.domain.skylight.provider.AccessGrid;
import xyz.ncookie.stargazer.domain.skylight.provider.CountrySkyRank;
import xyz.ncookie.stargazer.domain.skylight.provider.KoreaArea;
import xyz.ncookie.stargazer.domain.skylight.provider.KoreaSkyRank;
import xyz.ncookie.stargazer.domain.skylight.provider.LightsGrid;
import xyz.ncookie.stargazer.domain.skylight.provider.SkyBrightnessGrid;
import xyz.ncookie.stargazer.domain.skylight.provider.WorldSkyGrid;

/**
 * 좌표의 불빛 자료. 밤 추천이 장소마다 하늘 밝기와 둘레의 불빛을 찾을 때 쓴다.
 */
@Service
@RequiredArgsConstructor
public class SkyLightDomainService {

	// 정책: 기준 좌표에서 이 거리(km) 안의 가장 가까운 길이 속한 도로망을 출발지의 도로망으로 본다. 근거 자료가 없다.
	// 길이 없는 산속이나 물가에서 찾아도 둘레의 길로 이어지게 하되, 바다 한가운데는 답이 없게 하는 값이다.
	static final double ORIGIN_ROAD_REACH_KM = 5.0;

	// 나라별 순위표에서 남한의 코드(Natural Earth ADM0_A3)
	private static final String SOUTH_KOREA_CODE = "KOR";

	// 지구 평균 반지름 (km)
	private static final double EARTH_RADIUS_KM = 6371.0;

	private final SkyBrightnessGrid skyBrightnessGrid;
	private final WorldSkyGrid worldSkyGrid;
	private final KoreaSkyRank koreaSkyRank;
	private final CountrySkyRank countrySkyRank;
	private final KoreaArea koreaArea;
	private final AccessGrid accessGrid;
	private final LightsGrid lightsGrid;

	/**
	 * 좌표의 하늘 밝기와 둘레의 불빛. 자료가 있는 범위(한국 둘레) 밖이면 비어 있다.
	 */
	public Optional<SkyLight> findSkyLight(double lat, double lon) {
		return skyBrightnessGrid.lookup(lat, lon);
	}

	/**
	 * 세계 어디든 좌표의 하늘 밝기와 둘레의 불빛. 한국 격자가 덮는 곳은 그 값을, 밖이면 세계 조각에서 읽는다.
	 * 밤 평가는 지원 범위 안에서만 하므로 이 값은 지도에서 고른 자리의 하늘 밝기를 보여 줄 때만 쓴다.
	 *
	 * @return 세계 자료도 없는 곳(극지방, 조각이 없는 바다)이면 비어 있다
	 * @throws SkyLightException {@link SkyLightErrorCode#SKY_DATA_UNAVAILABLE}. 세계 조각을 받지 못했을 때
	 */
	public Optional<SkyLight> findSkyLightWorldwide(double lat, double lon) {
		Optional<SkyLight> korea = skyBrightnessGrid.lookup(lat, lon);
		return korea.isPresent() ? korea : worldSkyGrid.lookup(lat, lon);
	}

	/**
	 * 좌표가 든 약 300m 칸에서 지형 너머로 직접 보이는 먼 불빛. 지도에서 고른 자리의 카드에 보여 줄 때만 쓴다.
	 * 밤 평가, 하늘 등급, 더 어두운 곳 찾기는 이 값을 보지 않는다. 명소는 data.sql의 정밀한 lights_in_view를 쓴다.
	 *
	 * @return 바다, 남한 밖, 독도처럼 값이 없는 곳이면 비어 있다
	 */
	public Optional<LightsInView> findLightsInView(double lat, double lon) {
		return lightsGrid.lookup(lat, lon);
	}

	/**
	 * 서비스가 지원하는 좌표인지. 지원 범위는 하늘 밝기 격자가 덮는 범위(한국 둘레)다. 밤 판정의 핵심인 광해 자료가
	 * 그 안에만 있고, 시각도 한국 시간으로만 읽기 때문이다. 범위를 넓히는 일은 격자를 넓히는 일과 같다.
	 */
	public boolean isSupported(double lat, double lon) {
		return skyBrightnessGrid.covers(lat, lon);
	}

	/**
	 * 지원 범위 밖의 좌표면 {@link SkyLightErrorCode#UNSUPPORTED_AREA}로 막는다.
	 */
	public void requireSupported(double lat, double lon) {
		if (!isSupported(lat, lon)) {
			throw new SkyLightException(SkyLightErrorCode.UNSUPPORTED_AREA);
		}
	}

	/**
	 * 좌표보다 어두우면서 차로 닿을 수 있는 곳을 가까운 구간부터 찾는다. 고르는 규칙은 {@link DarkerPlaceFinder}에 있다.
	 *
	 * 후보는 좌표와 길로 이어진 칸이다. 배를 타야 닿는 섬은 뭍에서 찾을 때 나오지 않고, 섬에서 찾으면 그 섬 안에서만
	 * 나온다. 좌표 둘레에 길이 없거나 자료 범위 밖이면 비어 있다.
	 *
	 * @param tooBright   후보에서 뺄 곳. 둘레가 가로등과 건물로 밝은 칸을 가리는 기준은 밤 평가가 갖고 있어서 받아 쓴다
	 * @param lightsInView 후보에서 뺄 곳. 대표 지점이 든 약 300m 칸에서 먼 시내 불빛이 바로 보이는 칸을 가린다. 경계는
	 *                     밤 평가가 갖고 있어서 받아 쓴다. 불빛 값이 없는 칸은 빼지 않는다
	 */
	public List<DarkerPlace> findDarkerPlaces(double lat, double lon, int radiusKm, Predicate<SkyLight> tooBright,
		Predicate<LightsInView> lightsInView) {
		Optional<SkyLight> origin = skyBrightnessGrid.lookup(lat, lon);
		OptionalInt network = accessGrid.networkNear(lat, lon, ORIGIN_ROAD_REACH_KM);
		if (origin.isEmpty() || network.isEmpty()) {
			return List.of();
		}
		List<DarkerPlaceFinder.Candidate> candidates = new ArrayList<>();
		for (ReachableCell cell : accessGrid.cellsAround(lat, lon, radiusKm, network.getAsInt())) {
			double distanceKm = distanceKm(lat, lon, cell.latitude(), cell.longitude());
			if (distanceKm > radiusKm) {
				continue;
			}
			if (lightsGrid.lookup(cell.latitude(), cell.longitude()).filter(lightsInView).isPresent()) {
				continue;
			}
			skyBrightnessGrid.lookup(cell.latitude(), cell.longitude())
				.filter(sky -> !tooBright.test(sky))
				.ifPresent(sky -> candidates.add(new DarkerPlaceFinder.Candidate(cell, sky, distanceKm)));
		}
		return DarkerPlaceFinder.find(origin.get().skyBrightness(), candidates, radiusKm);
	}

	private static double distanceKm(double lat1, double lon1, double lat2, double lon2) {
		double dLat = Math.toRadians(lat2 - lat1);
		double dLon = Math.toRadians(lon2 - lon1);
		double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
			+ Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
			* Math.sin(dLon / 2) * Math.sin(dLon / 2);
		return 2 * EARTH_RADIUS_KM * Math.asin(Math.sqrt(a));
	}

	/**
	 * 좌표의 하늘 밝기가 남한 땅에서 몇 번째 칸으로 어두운지(1~100). 1이 가장 어둡다.
	 *
	 * @return 남한 밖의 좌표면 null. 격자가 덮는 일본과 북한의 땅에는 국내 순위를 말하지 않는다
	 */
	public Integer koreaRankOf(double lat, double lon, double skyBrightness) {
		return koreaArea.contains(lat, lon) ? koreaSkyRank.rankOf(skyBrightness) : null;
	}

	/**
	 * 좌표의 하늘 밝기가 그 나라 땅에서 몇 번째 칸으로 어두운지(1~100). 1이 가장 어둡다. 남한은 {@link #koreaRankOf}를 쓴다.
	 * 밤 평가와 하늘 등급에는 쓰지 않고 지도에서 고른 자리의 하늘 밝기를 보여 줄 때만 쓴다.
	 *
	 * @return 바다, 남극, 땅이 좁아 표에서 빠진 나라면 비어 있다. 표의 한국 줄은 고도 자료로 땅을 가리지 않은 것이라
	 *         남한의 순위로 내놓지 않는다. 남한 경계({@link KoreaArea})가 둘레 바다까지 감싸므로 거의 일어나지 않는다
	 */
	public Optional<CountryRank> countryRankOf(double lat, double lon, double skyBrightness) {
		return countrySkyRank.find(lat, lon, skyBrightness)
			.filter(rank -> !SOUTH_KOREA_CODE.equals(rank.code()));
	}
}
