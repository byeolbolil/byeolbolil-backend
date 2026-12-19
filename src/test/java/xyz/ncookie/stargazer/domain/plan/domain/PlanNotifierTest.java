package xyz.ncookie.stargazer.domain.plan.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Optional;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import xyz.ncookie.stargazer.domain.plan.model.PlanNotice;
import xyz.ncookie.stargazer.domain.plan.model.PlanNoticeKind;
import xyz.ncookie.stargazer.domain.plan.model.PlanOutlook;
import xyz.ncookie.stargazer.domain.plan.model.PlanTrigger;
import xyz.ncookie.stargazer.domain.plan.model.PlanWatch;
import xyz.ncookie.stargazer.domain.recommend.model.RecommendationLevel;
import xyz.ncookie.stargazer.global.time.NightDates;

/**
 * 계획 알림의 판단. 모든 시각은 한국 시간이고, 계획한 밤은 2026-12-24다.
 */
class PlanNotifierTest {

	private static final LocalDate NIGHT = LocalDate.of(2026, 12, 24);
	private static final Instant WINDOW_START = kst(NIGHT, 21, 0);
	/** 그 밤의 맑은 시간이 끝나는 때. 12-25 03:00 */
	private static final Instant NIGHT_END = kst(NIGHT.plusDays(1), 3, 0);

	private final PlanNotifier notifier = new PlanNotifier();

	private static Instant kst(LocalDate date, int hour, int minute) {
		return LocalDateTime.of(date, java.time.LocalTime.of(hour, minute)).atZone(NightDates.ZONE).toInstant();
	}

	private static PlanWatch told(RecommendationLevel level, Instant windowStart, Instant lastChange) {
		return new PlanWatch(7L, NIGHT, "강릉 안반데기", level, windowStart, lastChange);
	}

	private static Optional<PlanOutlook> now(RecommendationLevel level, Instant windowStart) {
		return Optional.of(new PlanOutlook(level, windowStart, NIGHT_END, null, null));
	}

	@Nested
	@DisplayName("예보가 바뀌었을 때")
	class Changed {

		@Test
		@DisplayName("등급이 알려 준 것과 같으면 보내지 않는다")
		void sameLevel() {
			assertThat(notifier.decide(PlanTrigger.FORECAST, kst(NIGHT.minusDays(2), 10, 0),
				told(RecommendationLevel.GOOD, WINDOW_START, null), now(RecommendationLevel.GOOD, WINDOW_START)))
				.isEmpty();
		}

		@Test
		@DisplayName("나빠지면 알리고, 같은 곳에 더 좋은 밤이 있으면 그 밤을 적는다")
		void worsenedNamesBetterNight() {
			Optional<PlanOutlook> worse = Optional.of(new PlanOutlook(RecommendationLevel.MAYBE, WINDOW_START, NIGHT_END,
				NIGHT.plusDays(1), null));

			Optional<PlanNotice> notice = notifier.decide(PlanTrigger.FORECAST, kst(NIGHT.minusDays(1), 10, 0),
				told(RecommendationLevel.STRONG, WINDOW_START, null), worse);

			assertThat(notice).get().satisfies(sent -> {
				assertThat(sent.kind()).isEqualTo(PlanNoticeKind.PLAN_CHANGED);
				assertThat(sent.title()).isEqualTo("내일 밤 별 보기 아쉬워요");
				assertThat(sent.body()).isEqualTo("강릉 안반데기 예보가 나빠졌어요. 모레 밤이 더 좋아요.");
				assertThat(sent.url()).isEqualTo("/plans/7");
				assertThat(sent.tag()).isEqualTo("plan-7");
			});
		}

		@Test
		@DisplayName("좋아져도 알린다")
		void improved() {
			Optional<PlanNotice> notice = notifier.decide(PlanTrigger.FORECAST, kst(NIGHT.minusDays(3), 10, 0),
				told(RecommendationLevel.NO, null, null), now(RecommendationLevel.GOOD, WINDOW_START));

			assertThat(notice).get().satisfies(sent -> {
				assertThat(sent.title()).isEqualTo("12월 24일 밤 별 보기 좋아요");
				assertThat(sent.body()).isEqualTo("강릉 안반데기 예보가 좋아졌어요. 밤 9시부터 맑아요.");
			});
		}

		@Test
		@DisplayName("나빠졌다가 알려 준 등급으로 되돌아오면 보내지 않는다")
		void flipBack() {
			// 알려 준 것은 GOOD. 그 뒤 MAYBE로 내려간 예보는 밤사이라 보내지 않았고, 이제 GOOD으로 돌아왔다
			assertThat(notifier.decide(PlanTrigger.MORNING, kst(NIGHT.minusDays(1), 8, 0),
				told(RecommendationLevel.GOOD, WINDOW_START, null), now(RecommendationLevel.GOOD, WINDOW_START)))
				.isEmpty();
		}

		@Test
		@DisplayName("아직 알려 준 등급이 없으면 보내지 않는다")
		void noBaseline() {
			assertThat(notifier.decide(PlanTrigger.FORECAST, kst(NIGHT.minusDays(1), 10, 0),
				told(null, null, null), now(RecommendationLevel.GOOD, WINDOW_START))).isEmpty();
		}

		@Test
		@DisplayName("평가가 없으면(예보를 받지 못했거나 길이 막혔으면) 보내지 않는다")
		void noOutlook() {
			assertThat(notifier.decide(PlanTrigger.FORECAST, kst(NIGHT.minusDays(1), 10, 0),
				told(RecommendationLevel.GOOD, WINDOW_START, null), Optional.empty())).isEmpty();
		}
	}

	@Nested
	@DisplayName("맑은 시간이 움직였을 때")
	class WindowShift {

		@Test
		@DisplayName("그날 밤에 2시간 움직이면 등급이 같아도 알린다")
		void twoHoursOnPlanDay() {
			Optional<PlanNotice> notice = notifier.decide(PlanTrigger.FORECAST, kst(NIGHT, 10, 0),
				told(RecommendationLevel.GOOD, WINDOW_START, null),
				now(RecommendationLevel.GOOD, WINDOW_START.plusSeconds(2 * 3600)));

			assertThat(notice).get().satisfies(sent -> {
				assertThat(sent.title()).isEqualTo("오늘 밤 맑은 시간이 바뀌었어요");
				assertThat(sent.body()).isEqualTo("강릉 안반데기 예보에서 이제 밤 11시부터 맑아요.");
			});
		}

		@Test
		@DisplayName("1시간 59분이면 보내지 않는다")
		void justUnderTwoHours() {
			assertThat(notifier.decide(PlanTrigger.FORECAST, kst(NIGHT, 10, 0),
				told(RecommendationLevel.GOOD, WINDOW_START, null),
				now(RecommendationLevel.GOOD, WINDOW_START.minusSeconds(2 * 3600 - 60)))).isEmpty();
		}

		@Test
		@DisplayName("앞당겨져도 2시간이면 알린다")
		void earlier() {
			assertThat(notifier.decide(PlanTrigger.FORECAST, kst(NIGHT, 10, 0),
				told(RecommendationLevel.GOOD, WINDOW_START, null),
				now(RecommendationLevel.GOOD, WINDOW_START.minusSeconds(2 * 3600)))).isPresent();
		}

		@Test
		@DisplayName("그날이 아니면 3시간 움직여도 보내지 않는다")
		void notPlanDay() {
			assertThat(notifier.decide(PlanTrigger.FORECAST, kst(NIGHT.minusDays(1), 10, 0),
				told(RecommendationLevel.GOOD, WINDOW_START, null),
				now(RecommendationLevel.GOOD, WINDOW_START.plusSeconds(3 * 3600)))).isEmpty();
		}

		@Test
		@DisplayName("새벽 4시 전은 아직 그 밤이다. 자정이 지나도 그날로 본다")
		void afterMidnightIsStillPlanDay() {
			assertThat(notifier.decide(PlanTrigger.FORECAST, kst(NIGHT.plusDays(1), 0, 30),
				told(RecommendationLevel.GOOD, WINDOW_START, null),
				now(RecommendationLevel.GOOD, WINDOW_START.plusSeconds(2 * 3600)))).isPresent();
		}
	}

	@Nested
	@DisplayName("밤 시간(23:00~08:00)")
	class QuietHours {

		@Test
		@DisplayName("22:59에는 보내고 23:00에는 미룬다")
		void quietStartsAt23() {
			PlanWatch watch = told(RecommendationLevel.GOOD, WINDOW_START, null);
			Optional<PlanOutlook> worse = now(RecommendationLevel.MAYBE, WINDOW_START);
			LocalDate dayBefore = NIGHT.minusDays(2);

			assertThat(notifier.decide(PlanTrigger.FORECAST, kst(dayBefore, 22, 59), watch, worse)).isPresent();
			assertThat(notifier.decide(PlanTrigger.FORECAST, kst(dayBefore, 23, 0), watch, worse)).isEmpty();
		}

		@Test
		@DisplayName("07:59에는 미루고, 08:00의 아침 확인에서 그때의 예보로 보낸다")
		void releasedAt8() {
			PlanWatch watch = told(RecommendationLevel.GOOD, WINDOW_START, null);
			Optional<PlanOutlook> worse = now(RecommendationLevel.MAYBE, WINDOW_START);
			LocalDate morning = NIGHT.minusDays(1);

			assertThat(notifier.decide(PlanTrigger.FORECAST, kst(morning, 7, 59), watch, worse)).isEmpty();
			assertThat(notifier.decide(PlanTrigger.MORNING, kst(morning, 8, 0), watch, worse))
				.get().extracting(PlanNotice::kind).isEqualTo(PlanNoticeKind.PLAN_CHANGED);
		}

		@Test
		@DisplayName("계획한 밤에는 23시가 넘어도 바로 보낸다")
		void ownNightSendsAtOnce() {
			assertThat(notifier.decide(PlanTrigger.FORECAST, kst(NIGHT, 23, 30),
				told(RecommendationLevel.GOOD, WINDOW_START, null), now(RecommendationLevel.NO, WINDOW_START)))
				.isPresent();
			assertThat(notifier.decide(PlanTrigger.FORECAST, kst(NIGHT.plusDays(1), 1, 0),
				told(RecommendationLevel.GOOD, WINDOW_START, null), now(RecommendationLevel.NO, WINDOW_START)))
				.isPresent();
		}

		@Test
		@DisplayName("계획한 밤 당일이라도 15:00 전의 밤 시간(새벽)은 미룬다")
		void earlyMorningOfPlanDayIsQuiet() {
			assertThat(notifier.decide(PlanTrigger.FORECAST, kst(NIGHT, 6, 0),
				told(RecommendationLevel.GOOD, WINDOW_START, null), now(RecommendationLevel.NO, WINDOW_START)))
				.isEmpty();
		}
	}

	@Nested
	@DisplayName("예고와 확정")
	class Fixed {

		@Test
		@DisplayName("바뀌지 않았어도 전날 20:00에 예고한다")
		void previewWithoutChange() {
			Optional<PlanNotice> notice = notifier.decide(PlanTrigger.PREVIEW, kst(NIGHT.minusDays(1), 20, 0),
				told(RecommendationLevel.GOOD, WINDOW_START, null), now(RecommendationLevel.GOOD, WINDOW_START));

			assertThat(notice).get().satisfies(sent -> {
				assertThat(sent.kind()).isEqualTo(PlanNoticeKind.PLAN_PREVIEW);
				assertThat(sent.title()).isEqualTo("내일 밤 별 보기 좋아요");
				assertThat(sent.body()).isEqualTo("강릉 안반데기에 가기로 한 밤이에요. 밤 9시부터 맑아요.");
			});
		}

		@Test
		@DisplayName("확정은 출발지가 있으면 떠날 시각을 적는다")
		void confirmWithDeparture() {
			Optional<PlanOutlook> outlook = Optional.of(new PlanOutlook(RecommendationLevel.STRONG, WINDOW_START,
				NIGHT_END, null, kst(NIGHT, 18, 30)));

			assertThat(notifier.decide(PlanTrigger.CONFIRM, kst(NIGHT, 15, 0),
				told(RecommendationLevel.STRONG, WINDOW_START, null), outlook))
				.get().extracting(PlanNotice::body)
				.isEqualTo("강릉 안반데기에 가기로 한 밤이에요. 밤 9시부터 맑아요. 저녁 6시 30분에 출발하면 맞춰 도착해요.");
		}

		@Test
		@DisplayName("바뀜을 알린 지 3시간이 안 됐으면 건너뛰고, 3시간이 되면 보낸다")
		void threeHourSuppression() {
			Instant confirmAt = kst(NIGHT, 15, 0);
			PlanWatch recent = told(RecommendationLevel.GOOD, WINDOW_START, confirmAt.minusSeconds(3 * 3600 - 1));
			PlanWatch old = told(RecommendationLevel.GOOD, WINDOW_START, confirmAt.minusSeconds(3 * 3600));

			assertThat(notifier.decide(PlanTrigger.CONFIRM, confirmAt, recent, now(RecommendationLevel.GOOD, WINDOW_START)))
				.isEmpty();
			assertThat(notifier.decide(PlanTrigger.CONFIRM, confirmAt, old, now(RecommendationLevel.GOOD, WINDOW_START)))
				.isPresent();
		}
	}

	@Nested
	@DisplayName("밤이 끝난 뒤")
	class AfterNight {

		@Test
		@DisplayName("맑은 시간이 끝난 뒤에는 바뀌어도 보내지 않는다. 끝나기 1분 전에는 보낸다")
		void nothingAfterEnd() {
			PlanWatch watch = told(RecommendationLevel.GOOD, WINDOW_START, null);
			Optional<PlanOutlook> worse = now(RecommendationLevel.NO, WINDOW_START);

			assertThat(notifier.decide(PlanTrigger.FORECAST, NIGHT_END.minusSeconds(60), watch, worse)).isPresent();
			assertThat(notifier.decide(PlanTrigger.FORECAST, NIGHT_END, watch, worse)).isEmpty();
		}
	}

	@Test
	@DisplayName("피드백 요청은 장소 이름을 넣어 묻는다")
	void feedbackRequest() {
		PlanNotice notice = notifier.feedbackRequest(told(RecommendationLevel.GOOD, WINDOW_START, null));

		assertThat(notice.kind()).isEqualTo(PlanNoticeKind.PLAN_FEEDBACK);
		assertThat(notice.title()).isEqualTo("어젯밤 별 보기는 어땠어요?");
		assertThat(notice.body()).isEqualTo("강릉 안반데기에서 본 하늘이 예보와 같았는지 알려 줘요.");
	}

	@Test
	@DisplayName("시각은 12시간제로 밤, 새벽, 저녁을 붙인다")
	void clockWords() {
		assertThat(PlanNotifier.clock(kst(NIGHT, 0, 0))).isEqualTo("밤 12시");
		assertThat(PlanNotifier.clock(kst(NIGHT, 2, 0))).isEqualTo("새벽 2시");
		assertThat(PlanNotifier.clock(kst(NIGHT, 19, 40))).isEqualTo("저녁 7시 40분");
		assertThat(PlanNotifier.clock(kst(NIGHT, 21, 0))).isEqualTo("밤 9시");
		assertThat(PlanNotifier.clock(kst(NIGHT, 15, 0))).isEqualTo("오후 3시");
	}
}
