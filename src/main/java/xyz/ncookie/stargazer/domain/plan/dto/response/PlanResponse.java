package xyz.ncookie.stargazer.domain.plan.dto.response;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonInclude;

import io.swagger.v3.oas.annotations.media.Schema;
import xyz.ncookie.stargazer.domain.feedback.model.PlanAnswer;
import xyz.ncookie.stargazer.domain.recommend.dto.response.NightRecommendationResponse;
import xyz.ncookie.stargazer.domain.recommend.dto.response.WeekOutlookResponse;

@JsonInclude(JsonInclude.Include.NON_NULL)
@Schema(description = "한 밤의 계획")
public record PlanResponse(
	Long id,
	@Schema(description = "밤이 시작하는 날짜", example = "2026-12-24")
	String date,
	@Schema(description = "PLANNED는 오늘 밤이나 다가오는 밤, PAST는 지난 밤")
	String status,
	Place place,
	@Schema(description = "이동 시간을 셈하는 출발지. 정하지 않았거나 지운 뒤면 빠진다")
	Origin origin,
	@Schema(description = "출발지에서 차로 걸리는 시간(분). 출발지가 없으면 빠진다", example = "150")
	Integer travelMinutes,
	@Schema(description = "맑은 시간 시작에 닿으려면 떠날 시각(한국 시간). 출발지나 맑은 시간이 없으면 빠진다", example = "18:30")
	String departAt,
	@Schema(description = "지금 예보로 본 그 밤. /recommendations/week의 nights[] 항목과 같다. "
		+ "지난 밤, 예보를 받지 못했을 때, 길이 막힌 밤에는 빠진다")
	WeekOutlookResponse.Night night,
	@Schema(description = "그 밤에 명소의 길이 막혀 있으면 true. 그 밖에는 빠진다")
	Boolean closed,
	@Schema(description = "마지막으로 화면이나 알림으로 알려 준 등급. 예보가 이것과 달라지면 알림이 간다")
	String lastToldLevel,
	@Schema(description = "그때", example = "2026-12-20T15:00:00+09:00")
	String lastToldAt,
	@Schema(description = "남긴 피드백. 없으면 빠진다")
	Feedback feedback,
	@Schema(description = "GET /plans/{id}에만 있다. 더 좋은 밤과 그 밤의 더 좋은 곳")
	Alternatives alternatives
) {

	public PlanResponse withAlternatives(Alternatives alternatives) {
		return new PlanResponse(id, date, status, place, origin, travelMinutes, departAt, night, closed, lastToldLevel,
			lastToldAt, feedback, alternatives);
	}

	@JsonInclude(JsonInclude.Include.NON_NULL)
	public record Place(
		@Schema(description = "SPOT은 명소, POINT는 좌표로 고른 곳")
		String type,
		@Schema(description = "SPOT일 때 명소 ID")
		Long spotId,
		String name,
		double latitude,
		double longitude,
		@Schema(description = "하늘 전체의 인공 밝기가 자연 밤하늘의 몇 배인지(ALR). /recommendations/week의 places[]와 같다. "
			+ "자료가 없는 곳이면 빠진다", example = "3.99")
		Double skyBrightness,
		@Schema(description = "하늘 밝기로 나눈 등급. NATURAL, DARK, RURAL, SUBURBAN, URBAN. 자료가 없는 곳이면 빠진다")
		String skyClass,
		@Schema(description = "하늘 밝기가 남한 땅에서 몇 번째 칸으로 어두운지(1~100). 자료가 없는 곳이면 빠진다", example = "21")
		Integer skyRank,
		@Schema(description = "국내 순위로 나눈 세 단계. DARKEST, DARKER, OTHER. 명소는 지형 너머의 불빛까지 본다. "
			+ "자료가 없는 곳이면 빠진다", example = "DARKER")
		String skyGrade
	) {
	}

	@JsonInclude(JsonInclude.Include.NON_NULL)
	public record Origin(double latitude, double longitude, String name) {
	}

	@JsonInclude(JsonInclude.Include.NON_NULL)
	public record Feedback(
		boolean went,
		Boolean matched,
		@JsonInclude(JsonInclude.Include.NON_EMPTY)
		List<String> reasons,
		String missedReason,
		String comment
	) {

		public static Feedback of(PlanAnswer answer) {
			return new Feedback(answer.went(), answer.matched(), answer.reasons().stream().map(Enum::name).toList(),
				answer.missedReason() != null ? answer.missedReason().name() : null, answer.comment());
		}
	}

	@Schema(description = "계획한 밤보다 등급이 높은 것들. 계획의 등급이 STRONG이면 둘 다 빈 배열이다")
	public record Alternatives(
		@Schema(description = "같은 곳의 이번 주 다른 밤 가운데 등급이 더 높은 밤. 날짜순")
		List<AlternativeNight> nights,
		@Schema(description = "같은 밤의 밤 추천에서 등급이 더 높은 곳. 추천 순서대로 세 곳까지. 항목은 밤 추천의 places[]와 같다")
		List<NightRecommendationResponse.Place> places
	) {
	}

	@JsonInclude(JsonInclude.Include.NON_NULL)
	public record AlternativeNight(
		String date,
		String level,
		NightRecommendationResponse.Window bestWindow
	) {

		public static AlternativeNight of(WeekOutlookResponse.Night night) {
			return new AlternativeNight(night.date(), night.level(), night.bestWindow());
		}
	}
}
