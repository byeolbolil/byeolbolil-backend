package xyz.ncookie.stargazer.mcp;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

import xyz.ncookie.stargazer.domain.recommend.dto.response.BestNightsResponse;
import xyz.ncookie.stargazer.domain.recommend.model.DarkPeriod;
import xyz.ncookie.stargazer.mcp.dto.RecommendSpotsResult;

/**
 * 나갈 만한 밤이 없을 때의 안내 글. 카드와 비서의 답이 같은 말을 하도록 여기서 한 번만 적는다.
 */
final class SkipAdvice {

	private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("M월 d일", Locale.KOREAN);
	private static final DateTimeFormatter DAY_OF_WEEK = DateTimeFormatter.ofPattern("M월 d일 EEEE", Locale.KOREAN);

	private SkipAdvice() {
	}

	static RecommendSpotsResult.Skip of(BestNightsResponse.Skip skip) {
		DarkPeriod dark = skip.darkPeriod();
		return new RecommendSpotsResult.Skip(
			skip.brightMoon() ? "맑은 밤에도 달이 밝아서 별이 적게 보여요." : "구름이 많아서 별을 보기 어려워요.",
			next(skip),
			text(skip.nextGoodNight()),
			dark != null ? text(dark.from()) : null,
			dark != null ? text(dark.until()) : null,
			text(skip.forecastFrom())
		);
	}

	private static String next(BestNightsResponse.Skip skip) {
		if (skip.nextGoodNight() != null) {
			return DAY_OF_WEEK.format(skip.nextGoodNight()) + " 밤은 예보가 좋아요. 그때를 노려 보세요.";
		}
		DarkPeriod dark = skip.darkPeriod();
		if (dark == null) {
			return null;
		}
		String when = dark.from().equals(dark.until())
			? DAY.format(dark.from()) + "을"
			: DAY.format(dark.from()) + "부터 " + DAY.format(dark.until()) + " 사이를";
		return "달빛이 약한 " + when + " 노려 보세요. 날씨는 " + DAY.format(skip.forecastFrom()) + "부터 볼 수 있어요.";
	}

	private static String text(LocalDate date) {
		return date != null ? date.toString() : null;
	}
}
