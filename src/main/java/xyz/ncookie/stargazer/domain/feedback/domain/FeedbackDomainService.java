package xyz.ncookie.stargazer.domain.feedback.domain;

import java.time.Instant;
import java.util.Collection;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Slice;
import org.springframework.stereotype.Service;

import lombok.RequiredArgsConstructor;
import xyz.ncookie.stargazer.domain.feedback.entity.Feedback;
import xyz.ncookie.stargazer.domain.feedback.entity.FeedbackCategory;
import xyz.ncookie.stargazer.domain.feedback.exception.FeedbackErrorCode;
import xyz.ncookie.stargazer.domain.feedback.exception.FeedbackException;
import xyz.ncookie.stargazer.domain.feedback.model.PlanAnswer;
import xyz.ncookie.stargazer.domain.feedback.model.PlanFeedbackSource;
import xyz.ncookie.stargazer.domain.feedback.repository.FeedbackRepository;

/**
 * 피드백의 규칙. 계획의 답은 다녀왔는지에 따라 고를 것이 정해진다.
 */
@Service
@RequiredArgsConstructor
public class FeedbackDomainService {

	private final FeedbackRepository feedbackRepository;

	/**
	 * 갔으면 같았는지를 고르고, 같지 않았으면 다른 점을 하나 이상 고른다. 가지 않았으면 까닭을 고른다.
	 * 해당하지 않는 칸을 보내면 400이다.
	 */
	public void validate(PlanAnswer answer) {
		if (answer.went()) {
			if (answer.missedReason() != null) {
				throw new FeedbackException(FeedbackErrorCode.ANSWER_MISMATCH);
			}
			if (answer.matched() == null) {
				throw new FeedbackException(FeedbackErrorCode.MATCHED_REQUIRED);
			}
			if (answer.matched() && !answer.reasons().isEmpty()) {
				throw new FeedbackException(FeedbackErrorCode.ANSWER_MISMATCH);
			}
			if (!answer.matched() && answer.reasons().isEmpty()) {
				throw new FeedbackException(FeedbackErrorCode.REASONS_REQUIRED);
			}
			return;
		}
		if (answer.matched() != null || !answer.reasons().isEmpty()) {
			throw new FeedbackException(FeedbackErrorCode.ANSWER_MISMATCH);
		}
		if (answer.missedReason() == null) {
			throw new FeedbackException(FeedbackErrorCode.MISSED_REASON_REQUIRED);
		}
	}

	public Feedback createPlanFeedback(PlanFeedbackSource source, PlanAnswer answer, Instant now) {
		validate(answer);
		return feedbackRepository.save(Feedback.ofPlan(source, blankToNull(answer), now));
	}

	public Feedback createGeneral(FeedbackCategory category, String comment, String path, Instant now) {
		return feedbackRepository.save(Feedback.general(category, comment.strip(),
			path == null || path.isBlank() ? null : path.strip(), now));
	}

	public boolean existsForPlan(Long planId) {
		return feedbackRepository.existsByPlanId(planId);
	}

	/** 계획마다 남긴 답 */
	public Map<Long, PlanAnswer> findAnswers(Collection<Long> planIds) {
		if (planIds.isEmpty()) {
			return Map.of();
		}
		return feedbackRepository.findAllByPlanIdIn(planIds).stream()
			.collect(Collectors.toMap(Feedback::getPlanId, Function.identity(), (first, second) -> first))
			.entrySet().stream()
			.collect(Collectors.toMap(Map.Entry::getKey, entry -> entry.getValue().answer()));
	}

	/** 새것부터 */
	public Slice<Feedback> findPage(int page, int size) {
		return feedbackRepository.findAllByOrderByCreatedAtDescIdDesc(PageRequest.of(page, size));
	}

	/** 지워지는 계획과의 연결을 끊는다. 피드백은 남는다 */
	public void detachPlans(Collection<Long> planIds) {
		if (!planIds.isEmpty()) {
			feedbackRepository.detachPlans(planIds);
		}
	}

	private static PlanAnswer blankToNull(PlanAnswer answer) {
		String comment = answer.comment() == null || answer.comment().isBlank() ? null : answer.comment().strip();
		return new PlanAnswer(answer.went(), answer.matched(), answer.reasons(), answer.missedReason(), comment);
	}
}
