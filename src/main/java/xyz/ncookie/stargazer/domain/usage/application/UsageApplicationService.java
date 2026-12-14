package xyz.ncookie.stargazer.domain.usage.application;

import java.time.Clock;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import xyz.ncookie.stargazer.domain.member.domain.MemberDomainService;
import xyz.ncookie.stargazer.domain.usage.application.dto.GetUsageCommand;
import xyz.ncookie.stargazer.domain.usage.application.dto.RecordEventCommand;
import xyz.ncookie.stargazer.domain.usage.application.dto.RecordVisitCommand;
import xyz.ncookie.stargazer.domain.usage.dto.response.UsageDailyResponse;
import xyz.ncookie.stargazer.domain.usage.entity.UsageKind;
import xyz.ncookie.stargazer.domain.usage.exception.UsageErrorCode;
import xyz.ncookie.stargazer.domain.usage.exception.UsageException;
import xyz.ncookie.stargazer.domain.usage.repository.UsageDailyRepository;
import xyz.ncookie.stargazer.global.time.NightDates;

/**
 * 방문과 MCP 도구 호출을 날마다 센다. 세는 일은 부가 기능이라, 실패해도 로그만 남기고 부른 쪽의 요청은 그대로 끝낸다.
 * 그래서 세는 메서드에는 트랜잭션을 두지 않는다. 쓰기는 저장소의 한 문장이 자기 트랜잭션에서 한다.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class UsageApplicationService {

	/** 정책: 한 번에 읽는 기간의 상한. 한 해 치를 넘겨 읽을 일이 없다 */
	static final int MAX_RANGE_DAYS = 366;

	private final UsageDailyRepository usageDailyRepository;
	private final MemberDomainService memberDomainService;
	private final Clock clock;

	public void recordVisit(RecordVisitCommand command) {
		increment(UsageKind.VISIT, command.usageName());
	}

	public void recordEvent(RecordEventCommand command) {
		increment(UsageKind.EVENT, command.event().name());
	}

	public void recordMcpToolCall(String toolName) {
		increment(UsageKind.MCP_TOOL, toolName);
	}

	@Transactional(readOnly = true)
	public List<UsageDailyResponse> daily(GetUsageCommand command) {
		memberDomainService.validateAdmin(memberDomainService.findById(command.adminId()));
		if (command.to().isBefore(command.from())
			|| ChronoUnit.DAYS.between(command.from(), command.to()) >= MAX_RANGE_DAYS) {
			throw new UsageException(UsageErrorCode.INVALID_RANGE);
		}
		return usageDailyRepository
			.findByUsageDateBetweenOrderByUsageDateAscKindAscNameAsc(command.from(), command.to()).stream()
			.map(UsageDailyResponse::from)
			.toList();
	}

	private void increment(UsageKind kind, String name) {
		try {
			usageDailyRepository.increment(today(), kind.name(), name);
		} catch (RuntimeException e) {
			log.warn("이용 수를 세지 못했습니다. kind={}, name={}", kind, name, e);
		}
	}

	/** 한국 시간의 오늘. 테스트의 Clock은 시간대를 바꾸지 않으므로 시각에서 바로 바꾼다 */
	private LocalDate today() {
		return clock.instant().atZone(NightDates.ZONE).toLocalDate();
	}
}
