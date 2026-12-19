package xyz.ncookie.stargazer.domain.plan.domain;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.Optional;

import org.springframework.stereotype.Component;

import xyz.ncookie.stargazer.domain.plan.model.PlanNotice;
import xyz.ncookie.stargazer.domain.plan.model.PlanNoticeKind;
import xyz.ncookie.stargazer.domain.plan.model.PlanOutlook;
import xyz.ncookie.stargazer.domain.plan.model.PlanTrigger;
import xyz.ncookie.stargazer.domain.plan.model.PlanWatch;
import xyz.ncookie.stargazer.domain.recommend.model.RecommendationLevel;
import xyz.ncookie.stargazer.global.time.NightDates;

/**
 * 계획 하나를 지금 알릴지, 무엇이라고 알릴지 정한다. 시각과 평가를 받기만 하고 바깥을 부르지 않는다
 * (docs/decisions.md 2026-12-20 "밤 계획과 피드백").
 *
 * - 예보가 바뀌면(FORECAST) 마지막으로 알려 준 등급과 견준다. 직전 예보가 아니라 알려 준 것과 견주므로 좋아져도 알리고,
 *   나빠졌다가 되돌아오면 알리지 않는다. 그날 밤의 계획이면 맑은 시간 시작이 2시간 넘게 움직여도 알린다.
 * - 23:00~08:00에는 바뀌어도 미룬다. 08:00(MORNING)에 그때의 예보로 같은 비교를 한 번 하므로, 밤사이 되돌아온 예보는
 *   알리지 않는다. 계획한 밤 당일 15:00부터 그 밤이 끝날 때까지는 미루지 않는다.
 * - 전날 20:00(PREVIEW)과 당일 15:00(CONFIRM)에는 바뀌지 않았어도 알린다. 다만 3시간 안에 바뀜을 알렸으면 건너뛴다.
 * - 그 밤의 맑은 시간이(없으면 어두운 시간이) 끝난 뒤에는 아무것도 보내지 않는다.
 */
@Component
public class PlanNotifier {

	private static final ZoneId ZONE = NightDates.ZONE;

	/** 정책: 그날 밤 맑은 시간 시작이 이만큼 움직이면 등급이 같아도 알린다. 출처 없음, 출발 계획을 다시 세울 만한 폭으로 정했다 */
	static final Duration WINDOW_SHIFT = Duration.ofHours(2);

	/** 정책: 바뀜을 알린 뒤 이 시간 안의 예고와 확정은 같은 말을 되풀이하므로 건너뛴다. 출처 없음 */
	static final Duration AFTER_CHANGE_QUIET = Duration.ofHours(3);

	/** 정책: 알림을 미루는 밤 시간. 23:00부터 다음 날 08:00 전까지다. 출처 없음 */
	static final LocalTime QUIET_FROM = LocalTime.of(23, 0);
	static final LocalTime QUIET_UNTIL = LocalTime.of(8, 0);

	/** 계획한 밤 당일 이 시각부터는 밤 시간에도 바로 알린다. 좋은 밤 알림의 확정 시각(AlertRun.AFTERNOON)과 같다 */
	static final LocalTime OWN_NIGHT_FROM = LocalTime.of(15, 0);

	/**
	 * @param outlook 지금 예보로 본 계획의 밤. 없으면 말할 것이 없어 보내지 않는다
	 */
	public Optional<PlanNotice> decide(PlanTrigger trigger, Instant now, PlanWatch watch, Optional<PlanOutlook> outlook) {
		if (outlook.isEmpty() || !now.isBefore(outlook.get().nightEnd())) {
			return Optional.empty();
		}
		PlanOutlook current = outlook.get();
		return switch (trigger) {
			case FORECAST, MORNING -> changed(now, watch, current);
			case PREVIEW -> afterQuietGap(now, watch) ? Optional.of(fixed(PlanNoticeKind.PLAN_PREVIEW, now, watch, current))
				: Optional.empty();
			case CONFIRM -> afterQuietGap(now, watch) ? Optional.of(fixed(PlanNoticeKind.PLAN_CONFIRM, now, watch, current))
				: Optional.empty();
		};
	}

	/** 다음 날 12:00에 한 번 묻는 피드백 요청 */
	public PlanNotice feedbackRequest(PlanWatch watch) {
		return new PlanNotice(PlanNoticeKind.PLAN_FEEDBACK, watch.planId(), watch.date(),
			"어젯밤 별 보기는 어땠어요?",
			watch.placeName() + "에서 본 하늘이 예보와 같았는지 알려 줘요.");
	}

	private Optional<PlanNotice> changed(Instant now, PlanWatch watch, PlanOutlook current) {
		if (watch.lastToldLevel() == null) {
			return Optional.empty();
		}
		boolean levelChanged = current.level() != watch.lastToldLevel();
		boolean shifted = isPlanDay(now, watch.date()) && watch.lastToldWindowStart() != null
			&& current.windowStart() != null
			&& Duration.between(watch.lastToldWindowStart(), current.windowStart()).abs().compareTo(WINDOW_SHIFT) >= 0;
		if (!levelChanged && !shifted) {
			return Optional.empty();
		}
		if (isQuiet(now) && !isOwnNight(now, watch.date(), current.nightEnd())) {
			return Optional.empty();
		}

		String night = nightWord(watch.date(), now);
		String place = watch.placeName();
		if (!levelChanged) {
			return Optional.of(new PlanNotice(PlanNoticeKind.PLAN_CHANGED, watch.planId(), watch.date(),
				night + " 맑은 시간이 바뀌었어요",
				place + " 예보에서 이제 " + clock(current.windowStart()) + "부터 맑아요."));
		}
		StringBuilder body = new StringBuilder(place);
		if (watch.lastToldLevel().isAbove(current.level())) {
			body.append(" 예보가 나빠졌어요.");
			if (current.betterNight() != null) {
				body.append(' ').append(nightWord(current.betterNight(), now)).append("이 더 좋아요.");
			}
		} else {
			body.append(" 예보가 좋아졌어요.");
			if (current.windowStart() != null) {
				body.append(' ').append(clock(current.windowStart())).append("부터 맑아요.");
			}
		}
		return Optional.of(new PlanNotice(PlanNoticeKind.PLAN_CHANGED, watch.planId(), watch.date(),
			night + " " + current.level().label(), body.toString()));
	}

	private static PlanNotice fixed(PlanNoticeKind kind, Instant now, PlanWatch watch, PlanOutlook current) {
		StringBuilder body = new StringBuilder(watch.placeName()).append("에 가기로 한 밤이에요.");
		if (current.windowStart() != null && current.level() != RecommendationLevel.NO) {
			body.append(' ').append(clock(current.windowStart())).append("부터 맑아요.");
			if (kind == PlanNoticeKind.PLAN_CONFIRM && current.departAt() != null && current.departAt().isAfter(now)) {
				body.append(' ').append(clock(current.departAt())).append("에 출발하면 맞춰 도착해요.");
			}
		}
		return new PlanNotice(kind, watch.planId(), watch.date(),
			nightWord(watch.date(), now) + " " + current.level().label(), body.toString());
	}

	private static boolean afterQuietGap(Instant now, PlanWatch watch) {
		return watch.lastChangeSentAt() == null
			|| Duration.between(watch.lastChangeSentAt(), now).compareTo(AFTER_CHANGE_QUIET) >= 0;
	}

	private static boolean isPlanDay(Instant now, LocalDate date) {
		return NightDates.tonight(now).equals(date);
	}

	static boolean isQuiet(Instant now) {
		LocalTime time = now.atZone(ZONE).toLocalTime();
		return !time.isBefore(QUIET_FROM) || time.isBefore(QUIET_UNTIL);
	}

	/** 계획한 밤 당일 15:00부터 그 밤이 끝날 때까지 */
	static boolean isOwnNight(Instant now, LocalDate date, Instant nightEnd) {
		Instant from = date.atTime(OWN_NIGHT_FROM).atZone(ZONE).toInstant();
		return !now.isBefore(from) && now.isBefore(nightEnd);
	}

	/** "오늘 밤", "내일 밤", "모레 밤", 그 뒤는 "12월 24일 밤" */
	static String nightWord(LocalDate date, Instant now) {
		LocalDate tonight = NightDates.tonight(now);
		if (date.equals(tonight)) {
			return "오늘 밤";
		}
		if (date.equals(tonight.plusDays(1))) {
			return "내일 밤";
		}
		if (date.equals(tonight.plusDays(2))) {
			return "모레 밤";
		}
		return date.getMonthValue() + "월 " + date.getDayOfMonth() + "일 밤";
	}

	/** 화면 문구 규칙(프론트 docs/DESIGN.md "문구")의 12시간제. "밤 9시", "저녁 7시 30분", "새벽 2시" */
	static String clock(Instant instant) {
		ZonedDateTime time = instant.atZone(ZONE);
		int hour = time.getHour();
		String part;
		int shown;
		if (hour == 0) {
			part = "밤";
			shown = 12;
		} else if (hour < 6) {
			part = "새벽";
			shown = hour;
		} else if (hour < 12) {
			part = "오전";
			shown = hour;
		} else if (hour == 12) {
			part = "낮";
			shown = 12;
		} else if (hour < 18) {
			part = "오후";
			shown = hour - 12;
		} else if (hour < 21) {
			part = "저녁";
			shown = hour - 12;
		} else {
			part = "밤";
			shown = hour - 12;
		}
		String text = part + " " + shown + "시";
		return time.getMinute() == 0 ? text : text + " " + time.getMinute() + "분";
	}
}
