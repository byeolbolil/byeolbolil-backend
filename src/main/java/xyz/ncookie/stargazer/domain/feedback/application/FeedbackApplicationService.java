package xyz.ncookie.stargazer.domain.feedback.application;

import java.time.Clock;

import org.springframework.data.domain.Slice;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import xyz.ncookie.stargazer.domain.feedback.application.dto.GetFeedbackCommand;
import xyz.ncookie.stargazer.domain.feedback.application.dto.SubmitFeedbackCommand;
import xyz.ncookie.stargazer.domain.feedback.domain.FeedbackDomainService;
import xyz.ncookie.stargazer.domain.feedback.domain.FeedbackRateLimiter;
import xyz.ncookie.stargazer.domain.feedback.dto.response.FeedbackCreatedResponse;
import xyz.ncookie.stargazer.domain.feedback.dto.response.FeedbackPageResponse;
import xyz.ncookie.stargazer.domain.feedback.entity.Feedback;
import xyz.ncookie.stargazer.domain.feedback.exception.FeedbackErrorCode;
import xyz.ncookie.stargazer.domain.feedback.exception.FeedbackException;
import xyz.ncookie.stargazer.domain.member.domain.MemberDomainService;

/**
 * 화면 어디서나 남기는 일반 피드백과, 관리자가 읽는 피드백 목록. 계획에서 온 피드백은 PlanApplicationService가 만든다.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class FeedbackApplicationService {

	private final FeedbackDomainService feedbackDomainService;
	private final FeedbackRateLimiter feedbackRateLimiter;
	private final MemberDomainService memberDomainService;
	private final Clock clock;

	@Transactional
	public FeedbackCreatedResponse submit(SubmitFeedbackCommand command) {
		if (!feedbackRateLimiter.tryAcquire(command.client())) {
			log.info("피드백 상한을 넘었습니다. client={}", command.client());
			throw new FeedbackException(FeedbackErrorCode.TOO_MANY_FEEDBACK);
		}
		Feedback feedback = feedbackDomainService.createGeneral(
			command.category(), command.comment(), command.path(), clock.instant());
		return new FeedbackCreatedResponse(feedback.getId());
	}

	@Transactional(readOnly = true)
	public FeedbackPageResponse list(GetFeedbackCommand command) {
		memberDomainService.validateAdmin(memberDomainService.findById(command.adminId()));
		Slice<Feedback> slice = feedbackDomainService.findPage(command.page(), command.size());
		return FeedbackPageResponse.of(slice.getNumber(), slice.getSize(), slice.hasNext(), slice.getContent());
	}
}
