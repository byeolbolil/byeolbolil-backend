package xyz.ncookie.stargazer.mcp.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

import xyz.ncookie.stargazer.domain.recommend.dto.response.SkyResponse;

/**
 * get_sky_brightness의 결과. 값의 뜻은 REST의 /api/v1/recommendations/sky와 같다.
 *
 * @param skyBrightness   하늘 전체의 인공 밝기가 자연 밤하늘의 몇 배인지(ALR)
 * @param skyClass        NATURAL, DARK, RURAL, SUBURBAN, URBAN
 * @param skyRank         그 나라 땅에서 하늘이 어두운 순서(1~100). 1이면 가장 어두운 1% 안이다
 * @param skyRankCountry  skyRank를 센 나라의 이름. 없으면 남한 안의 국내 순위다
 * @param litSurroundings 둘레 1km가 가로등과 건물 불빛으로 밝은지
 * @param lightsInView    그 자리(약 300m 칸)에서 지형 너머로 직접 보이는 먼 불빛. 남한 땅에서만 온다
 * @param supported       지원 범위(한국 둘레) 안인지. 거짓이면 그 자리의 밤 평가는 없다
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record SkyBrightnessResult(
	double latitude,
	double longitude,
	Double skyBrightness,
	String skyClass,
	Integer skyRank,
	String skyRankCountry,
	Boolean litSurroundings,
	SkyResponse.Lights lightsInView,
	boolean supported,
	String url
) {}
