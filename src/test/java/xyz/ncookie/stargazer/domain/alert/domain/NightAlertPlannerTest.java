package xyz.ncookie.stargazer.domain.alert.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static xyz.ncookie.stargazer.domain.recommend.model.RecommendationLevel.GOOD;
import static xyz.ncookie.stargazer.domain.recommend.model.RecommendationLevel.MAYBE;
import static xyz.ncookie.stargazer.domain.recommend.model.RecommendationLevel.NO;
import static xyz.ncookie.stargazer.domain.recommend.model.RecommendationLevel.STRONG;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import xyz.ncookie.stargazer.domain.alert.entity.NightAlertKind;
import xyz.ncookie.stargazer.domain.alert.model.AlertMessage;
import xyz.ncookie.stargazer.domain.alert.model.AlertPlace;
import xyz.ncookie.stargazer.domain.alert.model.AlertRun;
import xyz.ncookie.stargazer.domain.alert.model.PlaceNight;
import xyz.ncookie.stargazer.domain.alert.model.SentAlert;
import xyz.ncookie.stargazer.domain.recommend.model.ClosedPeriod;
import xyz.ncookie.stargazer.domain.recommend.model.RecommendationLevel;

class NightAlertPlannerTest {

	private static final LocalDate TONIGHT = LocalDate.of(2026, 12, 10);
	private static final LocalDate TOMORROW = TONIGHT.plusDays(1);
	private static final LocalDate DAY_AFTER = TONIGHT.plusDays(2);
	/** 한국 시간 21:00 */
	private static final Instant NINE_PM = Instant.parse("2026-12-10T12:00:00Z");

	private static final AlertPlace ANBANDEGI = new AlertPlace("강릉 안반데기", 1L, 37.6263, 128.7394, null);
	private static final AlertPlace YUKBAEK = new AlertPlace("평창 육백마지기", 2L, 37.5, 128.5,
		new ClosedPeriod(LocalDate.of(2026, 11, 30), LocalDate.of(2027, 4, 1)));
	private static final AlertPlace BACKYARD = new AlertPlace("우리 집 옥상", null, 37.50001, 127.0, null);

	private final NightAlertPlanner planner = new NightAlertPlanner();

	@Nested
	@DisplayName("20:00 예고")
	class Evening {

		@Test
		@DisplayName("내일 밤에 기준 등급 이상인 곳이 있으면 예고한다. 가장 좋은 곳을 앞에 적고 나머지는 수로 줄인다")
		void previewsTomorrow() {
			AlertMessage message = plan(AlertRun.EVENING, GOOD, List.of(
				night(BACKYARD, TOMORROW, GOOD, 60),
				night(ANBANDEGI, TOMORROW, STRONG, 80),
				night(ANBANDEGI, DAY_AFTER, STRONG, 90)), List.of()).orElseThrow();

			assertThat(message.kind()).isEqualTo(NightAlertKind.PREVIEW);
			assertThat(message.date()).isEqualTo(TOMORROW);
			assertThat(message.title()).isEqualTo("내일 밤 별 보기 아주 좋아요");
			assertThat(message.body()).isEqualTo("강릉 안반데기 외 1곳. 21:00부터 맑아요.");
			assertThat(message.url()).isEqualTo("/s/1/2026-12-11");
			assertThat(message.placeCount()).isEqualTo(2);
			assertThat(message.tag()).isEqualTo("night-2026-12-11");
		}

		@Test
		@DisplayName("내일 밤을 이미 예고했으면 모레 밤을 예고한다")
		void previewsDayAfterWhenTomorrowSent() {
			AlertMessage message = plan(AlertRun.EVENING, GOOD, List.of(
				night(ANBANDEGI, TOMORROW, STRONG, 80),
				night(ANBANDEGI, DAY_AFTER, GOOD, 50)), List.of(sent(TOMORROW, NightAlertKind.PREVIEW))).orElseThrow();

			assertThat(message.date()).isEqualTo(DAY_AFTER);
			assertThat(message.title()).isEqualTo("모레 밤 별 보기 좋아요");
		}

		@Test
		@DisplayName("같은 밤을 두 번 예고하지 않는다")
		void sameNightTwice() {
			assertThat(plan(AlertRun.EVENING, GOOD, List.of(night(ANBANDEGI, TOMORROW, STRONG, 80)),
				List.of(sent(TOMORROW, NightAlertKind.PREVIEW)))).isEmpty();
		}

		@Test
		@DisplayName("기준이 STRONG이면 GOOD인 밤은 예고하지 않는다. 경계인 STRONG은 예고한다")
		void threshold() {
			assertThat(plan(AlertRun.EVENING, STRONG, List.of(night(ANBANDEGI, TOMORROW, GOOD, 99)), List.of())).isEmpty();
			assertThat(plan(AlertRun.EVENING, STRONG, List.of(night(ANBANDEGI, TOMORROW, STRONG, 10)), List.of()))
				.isPresent();
			assertThat(plan(AlertRun.EVENING, GOOD, List.of(night(ANBANDEGI, TOMORROW, MAYBE, 99)), List.of())).isEmpty();
		}

		@Test
		@DisplayName("오늘 밤은 예고하지 않는다")
		void ignoresTonight() {
			assertThat(plan(AlertRun.EVENING, GOOD, List.of(night(ANBANDEGI, TONIGHT, STRONG, 80)), List.of())).isEmpty();
		}

		@Test
		@DisplayName("통제 중인 명소의 밤은 빼고 센다. 남은 곳이 없으면 보내지 않는다")
		void closedSpot() {
			Optional<AlertMessage> onlyClosed = plan(AlertRun.EVENING, GOOD,
				List.of(night(YUKBAEK, TOMORROW, STRONG, 99)), List.of());
			AlertMessage mixed = plan(AlertRun.EVENING, GOOD, List.of(
				night(YUKBAEK, TOMORROW, STRONG, 99),
				night(BACKYARD, TOMORROW, GOOD, 40)), List.of()).orElseThrow();

			assertThat(onlyClosed).isEmpty();
			assertThat(mixed.body()).isEqualTo("우리 집 옥상. 21:00부터 맑아요.");
			assertThat(mixed.url()).isEqualTo("/at/37.5,127/2026-12-11");
		}

		@Test
		@DisplayName("저장한 장소가 없는 사람에게는 보내지 않는다")
		void noPlaces() {
			assertThat(plan(AlertRun.EVENING, GOOD, List.of(), List.of())).isEmpty();
		}
	}

	@Nested
	@DisplayName("15:00 확정과 취소")
	class Afternoon {

		@Test
		@DisplayName("예고 없이 좋아진 밤도 확정을 보낸다")
		void confirmsWithoutPreview() {
			AlertMessage message = plan(AlertRun.AFTERNOON, GOOD, List.of(night(ANBANDEGI, TONIGHT, GOOD, 50)),
				List.of()).orElseThrow();

			assertThat(message.kind()).isEqualTo(NightAlertKind.CONFIRM);
			assertThat(message.title()).isEqualTo("오늘 밤 별 보기 좋아요");
			assertThat(message.body()).isEqualTo("강릉 안반데기. 21:00부터 맑아요.");
			assertThat(message.url()).isEqualTo("/s/1/2026-12-10");
		}

		@Test
		@DisplayName("예고한 밤이 그대로 좋으면 확정을 보낸다")
		void confirmsAfterPreview() {
			assertThat(plan(AlertRun.AFTERNOON, GOOD, List.of(night(ANBANDEGI, TONIGHT, STRONG, 80)),
				List.of(sent(TONIGHT, NightAlertKind.PREVIEW))))
				.map(AlertMessage::kind).contains(NightAlertKind.CONFIRM);
		}

		@Test
		@DisplayName("확정을 이미 보냈으면 다시 보내지 않는다")
		void confirmOnce() {
			assertThat(plan(AlertRun.AFTERNOON, GOOD, List.of(night(ANBANDEGI, TONIGHT, STRONG, 80)),
				List.of(sent(TONIGHT, NightAlertKind.CONFIRM)))).isEmpty();
		}

		@Test
		@DisplayName("예고 뒤에 나빠지면 예고의 장소와 주소로 취소를 보낸다")
		void cancelsAfterPreview() {
			AlertMessage message = plan(AlertRun.AFTERNOON, GOOD, List.of(night(ANBANDEGI, TONIGHT, MAYBE, 20)),
				List.of(sent(TONIGHT, NightAlertKind.PREVIEW))).orElseThrow();

			assertThat(message.kind()).isEqualTo(NightAlertKind.CANCEL);
			assertThat(message.title()).isEqualTo("오늘 밤은 별 보기 어려워졌어요");
			assertThat(message.body()).isEqualTo("알려 드린 강릉 안반데기의 예보가 나빠졌어요.");
			assertThat(message.url()).isEqualTo("/s/1/2026-12-10");
			assertThat(message.tag()).isEqualTo("night-2026-12-10");
		}

		@Test
		@DisplayName("예고하지 않은 밤이 나쁘면 아무것도 보내지 않는다")
		void noCancelWithoutPreview() {
			assertThat(plan(AlertRun.AFTERNOON, GOOD, List.of(night(ANBANDEGI, TONIGHT, NO, 0)), List.of())).isEmpty();
		}

		@Test
		@DisplayName("취소도 한 번만 보낸다")
		void cancelOnce() {
			assertThat(plan(AlertRun.AFTERNOON, GOOD, List.of(night(ANBANDEGI, TONIGHT, NO, 0)),
				List.of(sent(TONIGHT, NightAlertKind.PREVIEW), sent(TONIGHT, NightAlertKind.CANCEL)))).isEmpty();
		}

		@Test
		@DisplayName("예보를 받지 못해 평가한 곳이 없으면 예고했어도 취소하지 않는다")
		void noCancelWithoutForecast() {
			assertThat(plan(AlertRun.AFTERNOON, GOOD, List.of(), List.of(sent(TONIGHT, NightAlertKind.PREVIEW))))
				.isEmpty();
		}

		@Test
		@DisplayName("예고한 곳의 예보만 받지 못하면 다른 곳이 나빠도 취소하지 않는다. 예고한 곳이 나빠졌는지 모른다")
		void noCancelWhenPreviewedPlaceMissing() {
			assertThat(plan(AlertRun.AFTERNOON, GOOD, List.of(night(BACKYARD, TONIGHT, MAYBE, 30)),
				List.of(sent(TONIGHT, NightAlertKind.PREVIEW)))).isEmpty();
		}

		@Test
		@DisplayName("예고한 곳의 예보를 받지 못해도 다른 곳이 좋으면 확정을 보낸다")
		void confirmsOtherPlaceWhenPreviewedPlaceMissing() {
			AlertMessage message = plan(AlertRun.AFTERNOON, GOOD, List.of(night(BACKYARD, TONIGHT, GOOD, 50)),
				List.of(sent(TONIGHT, NightAlertKind.PREVIEW))).orElseThrow();

			assertThat(message.kind()).isEqualTo(NightAlertKind.CONFIRM);
			assertThat(message.placeName()).isEqualTo("우리 집 옥상");
		}

		@Test
		@DisplayName("예고한 곳이 통제 기간에 들면 남은 곳으로 판단한다")
		void closedSpotLeavesOthers() {
			assertThat(plan(AlertRun.AFTERNOON, GOOD, List.of(
				night(YUKBAEK, TONIGHT, STRONG, 99),
				night(ANBANDEGI, TONIGHT, MAYBE, 30)), List.of(sent(TONIGHT, NightAlertKind.PREVIEW))))
				.map(AlertMessage::kind).contains(NightAlertKind.CANCEL);
		}
	}

	private Optional<AlertMessage> plan(AlertRun run, RecommendationLevel threshold, List<PlaceNight> nights,
		List<SentAlert> sent) {
		return planner.plan(run, TONIGHT, threshold, nights, sent);
	}

	private static PlaceNight night(AlertPlace place, LocalDate date, RecommendationLevel level, double quality) {
		Instant clearFrom = level.isAbove(NO) ? NINE_PM : null;
		return new PlaceNight(place, date, level, quality, clearFrom);
	}

	private static SentAlert sent(LocalDate date, NightAlertKind kind) {
		return new SentAlert(date, kind, "강릉 안반데기", "/s/1/" + date);
	}
}
