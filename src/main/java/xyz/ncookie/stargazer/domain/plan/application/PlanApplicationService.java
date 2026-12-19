package xyz.ncookie.stargazer.domain.plan.application;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import lombok.extern.slf4j.Slf4j;
import tools.jackson.databind.ObjectMapper;
import xyz.ncookie.stargazer.domain.alert.domain.AlertDomainService;
import xyz.ncookie.stargazer.domain.alert.entity.AlertSetting;
import xyz.ncookie.stargazer.domain.feedback.domain.FeedbackDomainService;
import xyz.ncookie.stargazer.domain.feedback.model.PlanAnswer;
import xyz.ncookie.stargazer.domain.feedback.model.PlanFeedbackSource;
import xyz.ncookie.stargazer.domain.member.domain.MemberDomainService;
import xyz.ncookie.stargazer.domain.plan.application.dto.CreatePlanCommand;
import xyz.ncookie.stargazer.domain.plan.application.dto.SubmitPlanFeedbackCommand;
import xyz.ncookie.stargazer.domain.plan.application.dto.UpdatePlanCommand;
import xyz.ncookie.stargazer.domain.plan.domain.PlanDomainService;
import xyz.ncookie.stargazer.domain.plan.dto.response.PlanListResponse;
import xyz.ncookie.stargazer.domain.plan.dto.response.PlanResponse;
import xyz.ncookie.stargazer.domain.plan.entity.NightPlan;
import xyz.ncookie.stargazer.domain.plan.entity.PlanSnapshot;
import xyz.ncookie.stargazer.domain.plan.entity.PlanSnapshotKind;
import xyz.ncookie.stargazer.domain.plan.exception.PlanErrorCode;
import xyz.ncookie.stargazer.domain.plan.exception.PlanException;
import xyz.ncookie.stargazer.domain.recommend.dto.response.PlaceSky;
import xyz.ncookie.stargazer.domain.recommend.dto.response.WeekOutlookResponse;
import xyz.ncookie.stargazer.domain.recommend.model.RecommendationPolicy;
import xyz.ncookie.stargazer.domain.skylight.domain.SkyLightDomainService;
import xyz.ncookie.stargazer.domain.spot.domain.ObservationSpotDomainService;
import xyz.ncookie.stargazer.domain.spot.entity.ObservationSpot;
import xyz.ncookie.stargazer.global.time.NightDates;

/**
 * 밤 계획의 API(docs/decisions.md 2026-12-20 "밤 계획과 피드백").
 *
 * 밤 평가는 예보를 부르는 바깥 호출이라 트랜잭션 밖에서 하고, 읽고 쓰는 일만 짧은 트랜잭션으로 묶는다.
 * 평가는 알림 설정에 저장한 맑은 시간 기준을 쓴다. 설정이 없으면 기본 기준이다. 화면의 이번 주와 같은 기준이어야 계획과
 * 알림이 같은 등급을 말한다.
 */
@Slf4j
@Service
public class PlanApplicationService {

	private static final DateTimeFormatter CLOCK = DateTimeFormatter.ofPattern("HH:mm");

	private final PlanDomainService planDomainService;
	private final FeedbackDomainService feedbackDomainService;
	private final MemberDomainService memberDomainService;
	private final ObservationSpotDomainService observationSpotDomainService;
	private final SkyLightDomainService skyLightDomainService;
	private final AlertDomainService alertDomainService;
	private final PlanEvaluator planEvaluator;
	private final ObjectMapper objectMapper;
	private final TransactionTemplate transactionTemplate;
	private final Clock clock;

	public PlanApplicationService(
		PlanDomainService planDomainService,
		FeedbackDomainService feedbackDomainService,
		MemberDomainService memberDomainService,
		ObservationSpotDomainService observationSpotDomainService,
		SkyLightDomainService skyLightDomainService,
		AlertDomainService alertDomainService,
		PlanEvaluator planEvaluator,
		ObjectMapper objectMapper,
		PlatformTransactionManager transactionManager,
		Clock clock
	) {
		this.planDomainService = planDomainService;
		this.feedbackDomainService = feedbackDomainService;
		this.memberDomainService = memberDomainService;
		this.observationSpotDomainService = observationSpotDomainService;
		this.skyLightDomainService = skyLightDomainService;
		this.alertDomainService = alertDomainService;
		this.planEvaluator = planEvaluator;
		this.objectMapper = objectMapper;
		this.transactionTemplate = new TransactionTemplate(transactionManager);
		this.clock = clock;
	}

	public PlanResponse create(CreatePlanCommand command) {
		LocalDate tonight = tonight();
		planDomainService.validateDate(command.date(), tonight);
		Prepared prepared = transactionTemplate.execute(status -> {
			memberDomainService.findById(command.memberId());
			Place place = resolvePlace(command.spotId(), command.latitude(), command.longitude(), command.name());
			planDomainService.validateNoOtherPlan(command.memberId(), command.date(), null);
			return new Prepared(place, policyOf(command.memberId()));
		});

		PlanView draft = new PlanView(null, command.memberId(), command.date(), prepared.place().spotId(),
			prepared.place().name(), prepared.place().latitude(), prepared.place().longitude(), command.origin(),
			null, null, null, null, null, null, null);
		PlanEvaluation evaluation = planEvaluator.evaluate(draft, prepared.policy());

		Instant now = clock.instant();
		PlanView saved = transactionTemplate.execute(status -> {
			planDomainService.validateNoOtherPlan(command.memberId(), command.date(), null);
			NightPlan plan = planDomainService.create(memberDomainService.findById(command.memberId()), command.date(),
				prepared.place().spotId(), prepared.place().name(), prepared.place().latitude(),
				prepared.place().longitude(), now);
			if (command.origin() != null) {
				plan.changeOrigin(command.origin().latitude(), command.origin().longitude(), command.origin().name(), now);
			}
			recordTold(plan, evaluation, now);
			return PlanView.of(plan);
		});
		return responseOf(saved, evaluation, null, tonight);
	}

	public PlanListResponse list(Long memberId) {
		LocalDate tonight = tonight();
		Loaded loaded = transactionTemplate.execute(status -> {
			List<PlanView> plans = planDomainService.findActive(memberId,
					tonight.minusDays(PlanDomainService.FEEDBACK_DAYS), tonight.plusDays(PlanDomainService.SELECTABLE_DAYS - 1))
				.stream().map(PlanView::of).toList();
			Map<Long, PlanAnswer> answers = feedbackDomainService.findAnswers(plans.stream().map(PlanView::id).toList());
			return new Loaded(plans, answers, policyOf(memberId));
		});

		List<PlanResponse> upcoming = loaded.plans().stream()
			.filter(plan -> !plan.date().isBefore(tonight))
			.map(plan -> responseOf(plan, planEvaluator.evaluate(plan, loaded.policy()),
				loaded.answers().get(plan.id()), tonight))
			.toList();
		List<PlanResponse> feedbackDue = loaded.plans().stream()
			.filter(plan -> plan.date().isBefore(tonight) && plan.isFeedbackDue())
			.map(plan -> responseOf(plan, null, null, tonight))
			.toList();
		return new PlanListResponse(upcoming, feedbackDue);
	}

	public PlanResponse get(Long memberId, Long planId) {
		LocalDate tonight = tonight();
		Loaded loaded = load(memberId, planId);
		PlanView plan = loaded.plans().get(0);
		if (plan.date().isBefore(tonight)) {
			return responseOf(plan, null, loaded.answers().get(plan.id()), tonight)
				.withAlternatives(new PlanResponse.Alternatives(List.of(), List.of()));
		}
		PlanEvaluation evaluation = planEvaluator.evaluate(plan, loaded.policy());
		return responseOf(plan, evaluation, loaded.answers().get(plan.id()), tonight)
			.withAlternatives(planEvaluator.alternatives(plan, evaluation, loaded.policy()));
	}

	/**
	 * 날짜나 장소를 바꾸면 그때의 평가를 알려 준 것으로 다시 적고, 그 평가를 CREATED로 남긴다.
	 * 출발지만 바꾸면 알림의 기준은 그대로다.
	 */
	public PlanResponse update(UpdatePlanCommand command) {
		LocalDate tonight = tonight();
		if (command.date() != null) {
			planDomainService.validateDate(command.date(), tonight);
		}
		Prepared prepared = transactionTemplate.execute(status -> {
			NightPlan plan = planDomainService.findOwned(command.memberId(), command.planId());
			Place place = command.changesPlace()
				? resolvePlace(command.spotId(), command.latitude(), command.longitude(), command.name())
				: null;
			if (command.date() != null) {
				planDomainService.validateNoOtherPlan(command.memberId(), command.date(), plan.getId());
			}
			return new Prepared(place, policyOf(command.memberId()));
		});

		boolean reset = command.date() != null || prepared.place() != null;
		PlanEvaluation evaluation = null;
		if (reset) {
			PlanView current = transactionTemplate.execute(status ->
				PlanView.of(planDomainService.findOwned(command.memberId(), command.planId())));
			Place place = prepared.place();
			PlanView draft = new PlanView(current.id(), current.memberId(),
				command.date() != null ? command.date() : current.date(),
				place != null ? place.spotId() : current.spotId(),
				place != null ? place.name() : current.placeName(),
				place != null ? place.latitude() : current.latitude(),
				place != null ? place.longitude() : current.longitude(),
				command.origin() != null ? command.origin() : current.origin(),
				null, null, null, null, null, null, null);
			evaluation = planEvaluator.evaluate(draft, prepared.policy());
		}

		Instant now = clock.instant();
		PlanEvaluation evaluated = evaluation;
		Loaded saved = transactionTemplate.execute(status -> {
			NightPlan plan = planDomainService.findOwned(command.memberId(), command.planId());
			if (command.date() != null) {
				planDomainService.validateNoOtherPlan(command.memberId(), command.date(), plan.getId());
				plan.changeDate(command.date(), now);
			}
			Place place = prepared.place();
			if (place != null) {
				plan.changePlace(place.spotId(), place.name(), place.latitude(), place.longitude(), now);
			}
			if (command.origin() != null) {
				plan.changeOrigin(command.origin().latitude(), command.origin().longitude(), command.origin().name(), now);
			}
			if (evaluated != null) {
				recordTold(plan, evaluated, now);
			}
			return new Loaded(List.of(PlanView.of(plan)),
				feedbackDomainService.findAnswers(List.of(plan.getId())), prepared.policy());
		});
		PlanView plan = saved.plans().get(0);
		PlanEvaluation shown = evaluated;
		if (shown == null && !plan.date().isBefore(tonight)) {
			shown = planEvaluator.evaluate(plan, saved.policy());
		}
		return responseOf(plan, plan.date().isBefore(tonight) ? null : shown, saved.answers().get(plan.id()), tonight);
	}

	public void cancel(Long memberId, Long planId) {
		transactionTemplate.executeWithoutResult(status ->
			planDomainService.findOwned(memberId, planId).cancel(clock.instant()));
	}

	/**
	 * 계획한 밤을 두고 남기는 답. 회원을 가리키지 않게 장소, 밤, 마지막으로 적어 둔 평가를 피드백 줄에 옮겨 적는다.
	 */
	public PlanResponse submitFeedback(SubmitPlanFeedbackCommand command) {
		Instant now = clock.instant();
		transactionTemplate.executeWithoutResult(status -> {
			NightPlan plan = planDomainService.findOwned(command.memberId(), command.planId());
			planDomainService.validateFeedbackOpen(plan, now);
			if (feedbackDomainService.existsForPlan(plan.getId())) {
				throw new PlanException(PlanErrorCode.FEEDBACK_EXISTS);
			}
			PlanSnapshot snapshot = planDomainService.latestSnapshot(plan.getId()).orElse(null);
			PlanFeedbackSource source = new PlanFeedbackSource(
				plan.getId(),
				plan.getSpotId() != null ? "SPOT" : "POINT",
				plan.getSpotId(),
				plan.getPlaceName(),
				plan.getLatitude(),
				plan.getLongitude(),
				plan.getNightDate(),
				snapshot != null ? snapshot.getKind().name() : null,
				snapshot != null && snapshot.getLevel() != null ? snapshot.getLevel().name() : null,
				snapshot != null ? snapshot.getNightJson() : null,
				snapshot != null ? snapshot.getTakenAt() : null);
			feedbackDomainService.createPlanFeedback(source, command.answer(), now);
			plan.markFeedbackGiven(now);
		});
		return view(command.memberId(), command.planId());
	}

	/** 이 계획은 피드백을 다시 묻지 않는다. 여러 번 불러도 된다 */
	public PlanResponse skipFeedback(Long memberId, Long planId) {
		transactionTemplate.executeWithoutResult(status ->
			planDomainService.findOwned(memberId, planId).skipFeedback(clock.instant()));
		return view(memberId, planId);
	}

	/** 대안 없이 계획 하나 */
	private PlanResponse view(Long memberId, Long planId) {
		LocalDate tonight = tonight();
		Loaded loaded = load(memberId, planId);
		PlanView plan = loaded.plans().get(0);
		PlanEvaluation evaluation = plan.date().isBefore(tonight) ? null : planEvaluator.evaluate(plan, loaded.policy());
		return responseOf(plan, evaluation, loaded.answers().get(plan.id()), tonight);
	}

	private Loaded load(Long memberId, Long planId) {
		return transactionTemplate.execute(status -> {
			PlanView plan = PlanView.of(planDomainService.findOwned(memberId, planId));
			return new Loaded(List.of(plan), feedbackDomainService.findAnswers(List.of(plan.id())), policyOf(memberId));
		});
	}

	/** 화면에 보여 준 평가를 알려 준 것으로 적고, CREATED 기록을 남긴다. 평가가 없으면 기준을 비워 둔다 */
	private void recordTold(NightPlan plan, PlanEvaluation evaluation, Instant now) {
		plan.resetTold(evaluation.level(), evaluation.windowStart(), now);
		planDomainService.snapshot(plan, PlanSnapshotKind.CREATED, evaluation.level(), jsonOf(evaluation.night()), now);
	}

	private String jsonOf(WeekOutlookResponse.Night night) {
		return night != null ? objectMapper.writeValueAsString(night) : null;
	}

	/** 명소 하나, 또는 좌표와 이름. 둘 다 오거나 어느 쪽도 다 오지 않으면 400이다 */
	private Place resolvePlace(Long spotId, Double latitude, Double longitude, String name) {
		boolean pointGiven = latitude != null || longitude != null || name != null;
		if (spotId != null) {
			if (pointGiven) {
				throw new PlanException(PlanErrorCode.PLACE_REQUIRED);
			}
			ObservationSpot spot = observationSpotDomainService.findActiveById(spotId);
			return new Place(spot.getId(), spot.getTitle(), spot.getLatitude(), spot.getLongitude());
		}
		if (latitude == null || longitude == null || name == null || name.isBlank()) {
			throw new PlanException(PlanErrorCode.PLACE_REQUIRED);
		}
		skyLightDomainService.requireSupported(latitude, longitude);
		return new Place(null, name.strip(), latitude, longitude);
	}

	private RecommendationPolicy policyOf(Long memberId) {
		return alertDomainService.findSetting(memberId).map(AlertSetting::policy).orElse(RecommendationPolicy.DEFAULT);
	}

	private PlanResponse responseOf(PlanView plan, PlanEvaluation evaluation, PlanAnswer answer, LocalDate tonight) {
		boolean past = plan.date().isBefore(tonight);
		Integer travelMinutes = evaluation != null && evaluation.travel() != null ? evaluation.travel().minutes() : null;
		String departAt = evaluation != null && evaluation.departAt() != null
			? CLOCK.format(evaluation.departAt().atZone(NightDates.ZONE)) : null;
		// 하늘 값은 예보와 상관없어서, 평가가 없는 지난 밤에도 예보 없이 구해 싣는다
		PlaceSky sky = evaluation != null ? evaluation.sky() : planEvaluator.skyOf(plan);
		return new PlanResponse(
			plan.id(),
			plan.date().toString(),
			past ? "PAST" : "PLANNED",
			new PlanResponse.Place(plan.spotId() != null ? "SPOT" : "POINT", plan.spotId(), plan.placeName(),
				plan.latitude(), plan.longitude(), sky.skyBrightness(), sky.skyClass(), sky.skyRank(), sky.skyGrade()),
			plan.origin() != null
				? new PlanResponse.Origin(plan.origin().latitude(), plan.origin().longitude(), plan.origin().name())
				: null,
			travelMinutes,
			departAt,
			evaluation != null && !evaluation.closed() ? evaluation.night() : null,
			evaluation != null && evaluation.closed() ? Boolean.TRUE : null,
			plan.lastToldLevel() != null ? plan.lastToldLevel().name() : null,
			plan.lastToldAt() != null
				? plan.lastToldAt().atZone(NightDates.ZONE).format(DateTimeFormatter.ISO_OFFSET_DATE_TIME) : null,
			answer != null ? PlanResponse.Feedback.of(answer) : null,
			null
		);
	}

	private LocalDate tonight() {
		return NightDates.tonight(clock);
	}

	private record Place(Long spotId, String name, double latitude, double longitude) {
	}

	private record Prepared(Place place, RecommendationPolicy policy) {
	}

	private record Loaded(List<PlanView> plans, Map<Long, PlanAnswer> answers, RecommendationPolicy policy) {
	}
}
