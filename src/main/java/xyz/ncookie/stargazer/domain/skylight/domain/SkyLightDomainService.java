package xyz.ncookie.stargazer.domain.skylight.domain;

import java.util.Optional;

import org.springframework.stereotype.Service;

import lombok.RequiredArgsConstructor;
import xyz.ncookie.stargazer.domain.skylight.exception.SkyLightErrorCode;
import xyz.ncookie.stargazer.domain.skylight.exception.SkyLightException;
import xyz.ncookie.stargazer.domain.skylight.model.SkyLight;
import xyz.ncookie.stargazer.domain.skylight.provider.KoreaSkyRank;
import xyz.ncookie.stargazer.domain.skylight.provider.SkyBrightnessGrid;

/**
 * 좌표의 불빛 자료. 밤 추천이 장소마다 하늘 밝기와 둘레의 불빛을 찾을 때 쓴다.
 */
@Service
@RequiredArgsConstructor
public class SkyLightDomainService {

	private final SkyBrightnessGrid skyBrightnessGrid;
	private final KoreaSkyRank koreaSkyRank;

	/**
	 * 좌표의 하늘 밝기와 둘레의 불빛. 자료가 있는 범위(한국 둘레) 밖이면 비어 있다.
	 */
	public Optional<SkyLight> findSkyLight(double lat, double lon) {
		return skyBrightnessGrid.lookup(lat, lon);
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
	 * 하늘 밝기가 남한 땅에서 몇 번째 칸으로 어두운지(1~100). 1이 가장 어둡다.
	 */
	public int koreaRankOf(double skyBrightness) {
		return koreaSkyRank.rankOf(skyBrightness);
	}
}
