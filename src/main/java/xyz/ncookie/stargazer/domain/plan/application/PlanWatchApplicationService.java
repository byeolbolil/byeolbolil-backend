package xyz.ncookie.stargazer.domain.plan.application;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import lombok.extern.slf4j.Slf4j;
import tools.jackson.databind.ObjectMapper;
import xyz.ncookie.stargazer.domain.alert.application.AlertDelivery;
import xyz.ncookie.stargazer.domain.alert.domain.AlertDomainService;
import xyz.ncookie.stargazer.domain.alert.entity.AlertSetting;
import xyz.ncookie.stargazer.domain.alert.model.PushMessage;
import xyz.ncookie.stargazer.domain.plan.domain.PlanDomainService;
import xyz.ncookie.stargazer.domain.plan.domain.PlanNotifier;
import xyz.ncookie.stargazer.domain.plan.entity.NightPlan;
import xyz.ncookie.stargazer.domain.plan.entity.PlanSnapshotKind;
import xyz.ncookie.stargazer.domain.plan.model.PlanNotice;
import xyz.ncookie.stargazer.domain.plan.model.PlanNoticeKind;
import xyz.ncookie.stargazer.domain.plan.model.PlanOutlook;
import xyz.ncookie.stargazer.domain.plan.model.PlanTrigger;
import xyz.ncookie.stargazer.domain.recommend.model.RecommendationPolicy;
import xyz.ncookie.stargazer.domain.weather.domain.WeatherDomainService;
import xyz.ncookie.stargazer.domain.weather.model.ModelRun;
import xyz.ncookie.stargazer.global.time.NightDates;

/**
 * 다가오는 계획을 지켜보다 알린다(docs/decisions.md 2026-12-20 "밤 계획과 피드백").
 *
 * 무엇을 보낼지는 PlanNotifier가 정하고, 여기서는 계획을 모아 평가하고 보낸 뒤 기록한다. 보낸 계획은 그 평가를 "알려 준 것"으로
 * 적고, 알림마다 그때의 밤을 기록으로 남긴다. 당일 15:00에는 알림을 보내든 말든 그 밤을 DAY_OF로 남긴다.
 * 좋은 밤 알림의 켜고 끄기와 상관없이 그 사람의 모든 기기로 보낸다. 기기가 없거나 VAPID 키가 없으면 조용히 건너뛴다.
 * 한 계획의 실패는 그 계획에서 끝나고 다음 계획으로 넘어간다.
 */
@Slf4j
@Service
public class PlanWatchApplicationService {

	/** 예고와 피드백 요청은 다음 날 아침까지 기다려도 쓸모가 있다. 좋은 밤 알림의 예고와 같은 정책값이다 */
	private static final Duration LONG_TTL = Duration.ofHours(12);
	/** 확정과 바뀜은 그날 저녁 안에 닿아야 쓸모가 있다. 좋은 밤 알림의 확정과 같은 정책값이다 */
	private static final Duration SHORT_TTL = Duration.ofHours(6);

	private final PlanDomainService planDomainService;
	private final PlanNotifier planNotifier;
	private final PlanEvaluator planEvaluator;
	private final AlertDelivery alertDelivery;
	private final AlertDomainService alertDomainService;
	private final WeatherDomainService weatherDomainService;
	private final ObjectMapper objectMapper;
	private final TransactionTemplate transactionTemplate;
	private final Clock clock;

	/** 마지막으로 계획을 살핀 모델 실행. 서버를 다시 띄우면 비어서 한 번 더 살핀다. 알려 준 것과 견주므로 같은 알림은 다시 가지 않는다 */
	private volatile Instant watchedRun;

	public PlanWatchApplicationService(
		PlanDomainService planDomainService,
		PlanNotifier planNotifier,
		PlanEvaluator planEvaluator,
		AlertDelivery alertDelivery,
		AlertDomainService alertDomainService,
		WeatherDomainService weatherDomainService,
		ObjectMapper objectMapper,
		PlatformTransactionManager transactionManager,
		Clock clock
	) {
		this.planDomainService = planDomainService;
		this.planNotifier = planNotifier;
		this.planEvaluator = planEvaluator;
		this.alertDelivery = alertDelivery;
		this.alertDomainService = alertDomainService;
		this.weatherDomainService = weatherDomainService;
		this.objectMapper = objectMapper;
		this.transactionTemplate = new TransactionTemplate(transactionManager);
		this.clock = clock;
	}

	/**
	 * 새 모델 실행이 나왔으면 다가오는 계획을 모두 다시 평가한다. 실행 시각을 모르면 하지 않는다.
	 *
	 * @return 알림을 보낸 계획의 수
	 */
	public synchronized int checkForecast() {
		Optional<ModelRun> run = weatherDomainService.latestModelRun();
		if (run.isEmpty() || run.get().initialisedAt().equals(watchedRun)) {
			return 0;
		}
		int sent = watch(PlanTrigger.FORECAST);
		watchedRun = run.get().initialisedAt();
		return sent;
	}

	/**
	 * 한 까닭으로 계획을 살핀다. FORECAST와 MORNING은 오늘 밤부터 7일, PREVIEW는 내일 밤, CONFIRM은 오늘 밤의 계획이다.
	 *
	 * @return 알림을 보낸 계획의 수
	 */
	public int watch(PlanTrigger trigger) {
		LocalDate tonight = NightDates.tonight(clock);
		LocalDate from = switch (trigger) {
			case FORECAST, MORNING, CONFIRM -> tonight;
			case PREVIEW -> tonight.plusDays(1);
		};
		LocalDate to = switch (trigger) {
			case FORECAST, MORNING -> tonight.plusDays(PlanDomainService.SELECTABLE_DAYS - 1);
			case PREVIEW -> tonight.plusDays(1);
			case CONFIRM -> tonight;
		};
		List<Watched> plans = transactionTemplate.execute(status -> planDomainService.findToWatch(from, to).stream()
			.map(this::watchedOf)
			.toList());

		int sent = 0;
		for (Watched watched : plans) {
			try {
				if (process(trigger, watched)) {
					sent++;
				}
			} catch (RuntimeException e) {
				log.error("계획 {}의 {} 알림이 실패했다. 다음 계획으로 넘어간다", watched.plan().id(), trigger, e);
			}
		}
		log.info("계획 {} 살핌: 대상 {}개, 보낸 계획 {}개", trigger, plans.size(), sent);
		return sent;
	}

	/**
	 * 어젯밤 계획 가운데 피드백을 받지 않았고 건너뛰지도 묻지도 않은 것에 한 번 묻는다. 다시 묻지 않는다.
	 *
	 * @return 물은 계획의 수
	 */
	public int askFeedback() {
		if (!alertDelivery.isEnabled()) {
			log.info("VAPID 키가 없어 피드백 요청을 건너뛴다");
			return 0;
		}
		LocalDate yesterday = NightDates.tonight(clock).minusDays(1);
		List<Watched> plans = transactionTemplate.execute(status -> planDomainService.findToWatch(yesterday, yesterday)
			.stream()
			.filter(plan -> planDomainService.isFeedbackDue(plan) && plan.getFeedbackAskedAt() == null)
			.map(this::watchedOf)
			.toList());

		int asked = 0;
		for (Watched watched : plans) {
			try {
				PlanNotice notice = planNotifier.feedbackRequest(watched.plan().watch());
				if (deliver(watched, notice, false) > 0) {
					transactionTemplate.executeWithoutResult(status ->
						planDomainService.findById(watched.plan().id()).markFeedbackAsked(clock.instant()));
					asked++;
				}
			} catch (RuntimeException e) {
				log.error("계획 {}의 피드백 요청이 실패했다", watched.plan().id(), e);
			}
		}
		log.info("피드백 요청: 대상 {}개, 물은 계획 {}개", plans.size(), asked);
		return asked;
	}

	/** 그 밤이 지난 지 30일이 된 계획의 출발지를 지운다 */
	public int eraseOldOrigins() {
		LocalDate today = clock.instant().atZone(NightDates.ZONE).toLocalDate();
		Integer erased = transactionTemplate.execute(status -> planDomainService.eraseOldOrigins(today));
		log.info("계획의 출발지 {}개를 지웠다", erased);
		return erased != null ? erased : 0;
	}

	private boolean process(PlanTrigger trigger, Watched watched) {
		PlanView plan = watched.plan();
		PlanEvaluation evaluation = planEvaluator.evaluate(plan, watched.policy());
		Optional<PlanOutlook> outlook = evaluation.outlook();
		Instant now = clock.instant();

		if (trigger == PlanTrigger.CONFIRM) {
			transactionTemplate.executeWithoutResult(status -> planDomainService.snapshot(
				planDomainService.findById(plan.id()), PlanSnapshotKind.DAY_OF, evaluation.level(),
				jsonOf(evaluation), now));
		}
		// 계획을 만들 때 예보를 받지 못했으면 알려 준 등급이 없다. 처음 받은 평가를 조용히 기준으로 삼는다
		if ((trigger == PlanTrigger.FORECAST || trigger == PlanTrigger.MORNING)
			&& plan.lastToldLevel() == null && outlook.isPresent()) {
			transactionTemplate.executeWithoutResult(status -> planDomainService.findById(plan.id())
				.markTold(evaluation.level(), evaluation.windowStart(), now, false));
			return false;
		}

		Optional<PlanNotice> notice = planNotifier.decide(trigger, now, plan.watch(), outlook);
		if (notice.isEmpty()) {
			return false;
		}
		boolean urgent = notice.get().kind() == PlanNoticeKind.PLAN_CONFIRM
			|| (notice.get().kind() == PlanNoticeKind.PLAN_CHANGED && NightDates.tonight(now).equals(plan.date()));
		if (deliver(watched, notice.get(), urgent) == 0) {
			return false;
		}
		transactionTemplate.executeWithoutResult(status -> {
			NightPlan entity = planDomainService.findById(plan.id());
			entity.markTold(evaluation.level(), evaluation.windowStart(), now,
				notice.get().kind() == PlanNoticeKind.PLAN_CHANGED);
			planDomainService.snapshot(entity, PlanSnapshotKind.valueOf(notice.get().kind().name()), evaluation.level(),
				jsonOf(evaluation), now);
		});
		return true;
	}

	/** @return 받은 기기의 수. 기기가 없거나 VAPID 키가 없으면 0 */
	private int deliver(Watched watched, PlanNotice notice, boolean urgent) {
		if (!alertDelivery.isEnabled() || watched.targets().isEmpty()) {
			return 0;
		}
		Duration ttl = notice.kind() == PlanNoticeKind.PLAN_PREVIEW || notice.kind() == PlanNoticeKind.PLAN_FEEDBACK
			? LONG_TTL : SHORT_TTL;
		int accepted = alertDelivery.send(watched.targets(), new PushMessage(notice.kind().name(), notice.date(),
			notice.title(), notice.body(), notice.url(), notice.tag(), ttl, urgent));
		if (accepted == 0) {
			log.warn("계획 {}의 {} 알림을 받은 기기가 없다", notice.planId(), notice.kind());
		}
		return accepted;
	}

	private Watched watchedOf(NightPlan plan) {
		Long memberId = plan.getMember().getId();
		RecommendationPolicy policy = alertDomainService.findSetting(memberId)
			.map(AlertSetting::policy)
			.orElse(RecommendationPolicy.DEFAULT);
		return new Watched(PlanView.of(plan), policy, alertDelivery.targetsOf(memberId));
	}

	private String jsonOf(PlanEvaluation evaluation) {
		return evaluation.night() != null ? objectMapper.writeValueAsString(evaluation.night()) : null;
	}

	private record Watched(PlanView plan, RecommendationPolicy policy, List<AlertDelivery.Target> targets) {
	}
}
