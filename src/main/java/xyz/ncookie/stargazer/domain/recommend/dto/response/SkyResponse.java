package xyz.ncookie.stargazer.domain.recommend.dto.response;

import com.fasterxml.jackson.annotation.JsonInclude;

import io.swagger.v3.oas.annotations.media.Schema;
import xyz.ncookie.stargazer.domain.recommend.engine.NightAssessmentEngine;
import xyz.ncookie.stargazer.domain.recommend.model.LightCondition;
import xyz.ncookie.stargazer.domain.skylight.model.CountryRank;

@Schema(description = "한 좌표의 하늘 밝기. 예보는 보지 않는다")
@JsonInclude(JsonInclude.Include.NON_NULL)
public record SkyResponse(

	@Schema(description = "요청한 위도")
	double latitude,

	@Schema(description = "요청한 경도")
	double longitude,

	@Schema(description = "하늘 전체에서 평균한 인공 불빛이 자연 밤하늘 밝기의 몇 배인지(ALR). 한국 둘레는 한국 격자, 그 밖은 세계 자료에서 읽는다",
		example = "3.17")
	Double skyBrightness,

	@Schema(description = "하늘 밝기 등급. NATURAL, DARK, RURAL, SUBURBAN, URBAN 가운데 하나", example = "RURAL")
	String skyClass,

	@Schema(description = "하늘 밝기가 그 나라 땅에서 몇 번째 칸으로 어두운지(1~100). 1이면 가장 어두운 1% 안이다. "
		+ "skyRankCountry가 없으면 남한 안의 국내 순위이고, 있으면 그 나라 안의 순위다. 바다, 남극, 땅이 좁은 나라면 빠진다",
		example = "21")
	Integer skyRank,

	@Schema(description = "skyRank를 센 나라의 이름. 남한 밖에서만 온다", example = "일본")
	String skyRankCountry,

	@Schema(description = "둘레 1km가 가로등과 건물 불빛으로 밝은지. 밝으면 밤 추천에서 맑아도 '별 보기 아쉬워요'까지만 준다",
		example = "false")
	Boolean litSurroundings,

	@Schema(description = "지원 범위(한국 둘레) 안인지. 참이면 이 좌표로 이번 주 밤과 달력을 물을 수 있고, 거짓이면 하늘 밝기만 있다",
		example = "true")
	boolean supported
) {

	/**
	 * @param light       순위는 남한의 국내 순위만 싣는다. 밤 평가와 같은 값이다
	 * @param countryRank 남한 밖에서 그 나라 안의 순위. 국내 순위가 있으면 쓰지 않는다
	 */
	public static SkyResponse of(double latitude, double longitude, LightCondition light, CountryRank countryRank,
		boolean supported) {
		Boolean lit = (light.nearbyRadiance() != null) ? NightAssessmentEngine.hasLitSurroundings(light) : null;
		Integer rank = SkyValues.rank(light);
		String rankCountry = null;
		if (rank == null && countryRank != null) {
			rank = countryRank.rank();
			rankCountry = countryRank.name();
		}
		return new SkyResponse(latitude, longitude, SkyValues.brightness(light), SkyValues.className(light),
			rank, rankCountry, lit, supported);
	}
}
