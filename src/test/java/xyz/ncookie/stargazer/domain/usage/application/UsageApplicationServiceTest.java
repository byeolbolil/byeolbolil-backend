package xyz.ncookie.stargazer.domain.usage.application;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessResourceFailureException;

import xyz.ncookie.stargazer.domain.member.domain.MemberDomainService;
import xyz.ncookie.stargazer.domain.usage.application.dto.RecordVisitCommand;
import xyz.ncookie.stargazer.domain.usage.entity.VisitLanding;
import xyz.ncookie.stargazer.domain.usage.entity.VisitSource;
import xyz.ncookie.stargazer.domain.usage.repository.UsageDailyRepository;

class UsageApplicationServiceTest {

	private final UsageDailyRepository repository = mock(UsageDailyRepository.class);

	// 한국 시간 2026-12-13 00:30
	private final UsageApplicationService service = new UsageApplicationService(repository,
		mock(MemberDomainService.class), Clock.fixed(Instant.parse("2026-12-12T15:30:00Z"), ZoneOffset.UTC));

	@Test
	@DisplayName("한국 날짜로 센다")
	void koreaDate() {
		service.recordMcpToolCall("search_spots");

		verify(repository).increment(LocalDate.of(2026, 12, 13), "MCP_TOOL", "search_spots");
	}

	@Test
	@DisplayName("세지 못해도 예외를 내지 않는다")
	void failureIsSwallowed() {
		when(repository.increment(any(), anyString(), anyString()))
			.thenThrow(new DataAccessResourceFailureException("DB가 없다"));

		assertThatCode(() -> service.recordVisit(new RecordVisitCommand(VisitSource.MCP, VisitLanding.SPOT)))
			.doesNotThrowAnyException();
		assertThatCode(() -> service.recordMcpToolCall("search_spots")).doesNotThrowAnyException();
	}
}
