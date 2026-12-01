package xyz.ncookie.stargazer.domain.alert.domain;

import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Component;

import xyz.ncookie.stargazer.domain.alert.entity.NightAlertKind;
import xyz.ncookie.stargazer.domain.alert.model.AlertMessage;
import xyz.ncookie.stargazer.domain.alert.model.AlertRun;
import xyz.ncookie.stargazer.domain.alert.model.PlaceNight;
import xyz.ncookie.stargazer.domain.alert.model.SentAlert;
import xyz.ncookie.stargazer.domain.recommend.model.RecommendationLevel;
import xyz.ncookie.stargazer.global.time.NightDates;

/**
 * 한 사람의 저장한 장소 평가를 보고 이번 실행에 보낼 알림을 하나 고른다. 시각과 평가를 받기만 하고 바깥을 부르지 않는다.
 *
 * - 20:00(EVENING): 내일 밤부터 모레 밤까지, 기준 등급 이상인 곳이 있고 아직 예고하지 않은 첫 밤을 예고한다.
 *   한 번에 한 건만 보내므로 두 밤이 다 좋으면 내일 밤만 보내고, 모레 밤은 다음 날 저녁에 내일 밤으로 다시 본다.
 * - 15:00(AFTERNOON): 오늘 밤에 기준 등급 이상인 곳이 있으면 확정을 보낸다. 예고했는지는 보지 않는다.
 *   하나도 없고 예고를 보냈으면 취소를 보낸다. 다만 예고에 적은 장소를 오늘 평가하지 못했으면(예보를 받지 못했으면)
 *   나빠졌는지 모르므로 보내지 않는다. 장소는 예고의 주소로 맞춘다.
 * - 같은 밤에 같은 종류는 한 번만 보낸다. 겨울 통제 기간인 명소의 그 밤은 없는 것으로 본다.
 */
@Component
public class NightAlertPlanner {

	private static final ZoneId ZONE = NightDates.ZONE;
	private static final DateTimeFormatter CLOCK = DateTimeFormatter.ofPattern("HH:mm");

	/** 같은 등급이면 질이 높은 곳, 그래도 같으면 이름순. 밤 추천의 순위(NightRecommendationDomainService.rank)와 같은 차례다 */
	private static final Comparator<PlaceNight> BEST_FIRST = Comparator
		.comparing(PlaceNight::level).reversed()
		.thenComparing(Comparator.comparingDouble(PlaceNight::quality).reversed())
		.thenComparing(night -> night.place().name());

	/**
	 * @param tonight   오늘 밤(NightDates.tonight)
	 * @param threshold 이 등급 이상인 밤만 알린다
	 * @param nights    저장한 장소마다 평가한 밤. 예보가 닿지 않은 밤은 없다
	 * @param sent      이미 보낸 알림
	 */
	public Optional<AlertMessage> plan(
		AlertRun run,
		LocalDate tonight,
		RecommendationLevel threshold,
		List<PlaceNight> nights,
		Collection<SentAlert> sent
	) {
		List<PlaceNight> open = nights.stream().filter(night -> !night.place().isClosedOn(night.date())).toList();
		return switch (run) {
			case EVENING -> preview(run.firstNight(tonight), run.nights(), tonight, threshold, open, sent);
			case AFTERNOON -> confirmOrCancel(tonight, threshold, open, sent);
		};
	}

	private Optional<AlertMessage> preview(
		LocalDate first, int days, LocalDate tonight, RecommendationLevel threshold, List<PlaceNight> nights,
		Collection<SentAlert> sent
	) {
		for (int offset = 0; offset < days; offset++) {
			LocalDate date = first.plusDays(offset);
			if (find(sent, date, NightAlertKind.PREVIEW).isPresent()) {
				continue;
			}
			List<PlaceNight> good = goodOn(date, threshold, nights);
			if (!good.isEmpty()) {
				String day = date.equals(tonight.plusDays(1)) ? "내일" : "모레";
				return Optional.of(good(NightAlertKind.PREVIEW, date, day + " 밤", good));
			}
		}
		return Optional.empty();
	}

	private Optional<AlertMessage> confirmOrCancel(
		LocalDate tonight, RecommendationLevel threshold, List<PlaceNight> nights, Collection<SentAlert> sent
	) {
		List<PlaceNight> good = goodOn(tonight, threshold, nights);
		if (!good.isEmpty()) {
			if (find(sent, tonight, NightAlertKind.CONFIRM).isPresent()) {
				return Optional.empty();
			}
			return Optional.of(good(NightAlertKind.CONFIRM, tonight, "오늘 밤", good));
		}
		Optional<SentAlert> preview = find(sent, tonight, NightAlertKind.PREVIEW);
		if (preview.isEmpty() || find(sent, tonight, NightAlertKind.CANCEL).isPresent()) {
			return Optional.empty();
		}
		SentAlert previewed = preview.get();
		boolean previewedPlaceEvaluated = nights.stream()
			.anyMatch(night -> night.date().equals(tonight) && night.place().urlFor(tonight).equals(previewed.url()));
		if (!previewedPlaceEvaluated) {
			return Optional.empty();
		}
		return Optional.of(new AlertMessage(
			NightAlertKind.CANCEL, tonight,
			"오늘 밤은 별 보기 어려워졌어요",
			"알려 드린 " + previewed.placeName() + "의 예보가 나빠졌어요.",
			previewed.url(), previewed.placeName(), 0));
	}

	private static AlertMessage good(NightAlertKind kind, LocalDate date, String night, List<PlaceNight> good) {
		PlaceNight best = good.get(0);
		String title = night + " " + (best.level() == RecommendationLevel.STRONG ? "별 보기 아주 좋아요" : "별 보기 좋아요");
		StringBuilder body = new StringBuilder(best.place().name());
		if (good.size() > 1) {
			body.append(" 외 ").append(good.size() - 1).append("곳");
		}
		body.append('.');
		if (best.clearFrom() != null) {
			body.append(' ').append(CLOCK.format(best.clearFrom().atZone(ZONE))).append("부터 맑아요.");
		}
		return new AlertMessage(kind, date, title, body.toString(), best.place().urlFor(date), best.place().name(),
			good.size());
	}

	private static List<PlaceNight> goodOn(LocalDate date, RecommendationLevel threshold, List<PlaceNight> nights) {
		return nights.stream()
			.filter(night -> night.date().equals(date))
			.filter(night -> !threshold.isAbove(night.level()))
			.sorted(BEST_FIRST)
			.toList();
	}

	private static Optional<SentAlert> find(Collection<SentAlert> sent, LocalDate date, NightAlertKind kind) {
		return sent.stream().filter(alert -> alert.date().equals(date) && alert.kind() == kind).findFirst();
	}
}
