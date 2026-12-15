package xyz.ncookie.stargazer.mcp.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

import xyz.ncookie.stargazer.domain.recommend.dto.response.NightRecommendationResponse;

/**
 * 그 밤의 달을 사람이 쓰는 말로 적은 것. REST의 moon에 있는 밝은 면의 비율은 싣지 않는다. 비서가 그 값을 "달이 91% 차서"처럼
 * 그대로 옮겨 적기 때문이다.
 *
 * @param phase 달 모양의 이름(예: 보름에 가까운 달)
 * @param rise  달이 뜨는 시각. 그 밤에 뜨지 않으면 없다
 * @param set   달이 지는 시각. 그 밤에 지지 않으면 없다
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record MoonView(String phase, String rise, String set) {

	public static MoonView of(NightRecommendationResponse.Moon moon) {
		return (moon != null) ? new MoonView(phaseName(moon.illuminatedFraction(), moon.waxing()), moon.rise(), moon.set())
			: null;
	}

	/**
	 * 웹 화면(프론트 lib/tonight/moon.ts의 moonPhaseName)과 같은 이름. 글만으로는 "차오르는 달"이 얼마나 밝은지 알 수 없어서
	 * 보름 앞뒤를 하나 더 나눴다. 끊는 자리는 흔히 쓰는 말에 맞춘 것이고 판정에는 쓰지 않는다.
	 */
	static String phaseName(double fraction, boolean waxing) {
		if (fraction < 0.03) {
			return "달이 거의 없는 그믐";
		}
		if (fraction >= 0.97) {
			return "보름달";
		}
		if (fraction >= 0.85) {
			return "보름에 가까운 달";
		}
		if (fraction < 0.35) {
			return waxing ? "초승달" : "그믐달";
		}
		if (fraction < 0.65) {
			return waxing ? "상현달" : "하현달";
		}
		return waxing ? "차오르는 달" : "기우는 달";
	}
}
