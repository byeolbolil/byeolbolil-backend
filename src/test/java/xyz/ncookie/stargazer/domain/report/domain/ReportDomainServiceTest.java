package xyz.ncookie.stargazer.domain.report.domain;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import xyz.ncookie.stargazer.domain.member.entity.Member;
import xyz.ncookie.stargazer.domain.report.entity.ObservationReport;
import xyz.ncookie.stargazer.domain.report.entity.ReportOutcome;
import xyz.ncookie.stargazer.domain.report.exception.ReportErrorCode;
import xyz.ncookie.stargazer.domain.report.exception.ReportException;
import xyz.ncookie.stargazer.domain.report.repository.ObservationReportRepository;

/**
 * 후기를 남길 수 있는 밤의 범위. 아직 오지 않은 밤만 막고, 새벽 4시 전에는 지난 저녁에 시작한 밤이 오늘 밤이다.
 * 2026-11-29에 7일 전까지였던 제한을 풀었다(docs/decisions.md "근처 후기와 좌표 후기").
 */
class ReportDomainServiceTest {

	private static final LocalDate TONIGHT = LocalDate.of(2026, 11, 28);

	@Nested
	@DisplayName("저녁 9시 (한국 시간 2026-11-28 21:00)")
	class Evening {

		private final ReportDomainService service = at("2026-11-28T12:00:00Z");

		@Test
		@DisplayName("오늘 밤은 남길 수 있다")
		void tonight() {
			assertThatCode(() -> service.validateNight(TONIGHT)).doesNotThrowAnyException();
		}

		@Test
		@DisplayName("내일 밤은 남길 수 없다")
		void tomorrow() {
			assertOutOfRange(service, TONIGHT.plusDays(1));
		}

		@Test
		@DisplayName("어제 밤과 몇 해 전의 밤도 남길 수 있다")
		void pastNights() {
			assertThatCode(() -> service.validateNight(TONIGHT.minusDays(1))).doesNotThrowAnyException();
			assertThatCode(() -> service.validateNight(TONIGHT.minusDays(8))).doesNotThrowAnyException();
			assertThatCode(() -> service.validateNight(LocalDate.of(2019, 8, 3))).doesNotThrowAnyException();
		}
	}

	@Nested
	@DisplayName("새벽 4시 경계")
	class Rollover {

		@Test
		@DisplayName("새벽 3시 59분에는 지난 저녁에 시작한 밤이 오늘 밤이라 그날 날짜의 밤은 아직 내일 밤이다")
		void justBefore() {
			ReportDomainService service = at("2026-11-28T18:59:00Z"); // 한국 시간 11-29 03:59

			assertThatCode(() -> service.validateNight(TONIGHT)).doesNotThrowAnyException();
			assertOutOfRange(service, TONIGHT.plusDays(1));
		}

		@Test
		@DisplayName("새벽 4시부터는 그날 저녁에 시작하는 밤이 오늘 밤이다")
		void atRollover() {
			ReportDomainService service = at("2026-11-28T19:00:00Z"); // 한국 시간 11-29 04:00

			assertThatCode(() -> service.validateNight(TONIGHT.plusDays(1))).doesNotThrowAnyException();
			assertOutOfRange(service, TONIGHT.plusDays(2));
		}
	}

	@Nested
	@DisplayName("좌표 후기의 하루 상한")
	class DailyLimit {

		private final ObservationReportRepository repository = mock(ObservationReportRepository.class);
		// 한국 시간 2026-11-29 01:00. 오늘은 11-29이고 그 자정은 11-28T15:00Z다
		private final ReportDomainService service = new ReportDomainService(repository,
			Clock.fixed(Instant.parse("2026-11-28T16:00:00Z"), ZoneOffset.UTC));

		@Test
		@DisplayName("한국 시간 자정부터 새로 만든 수를 세어 9개면 되고 10개면 429다")
		void boundary() {
			given(repository.findAllByMember_IdAndSpotIsNullAndNightDate(1L, TONIGHT)).willReturn(List.of());
			given(repository.countByMember_IdAndSpotIsNullAndCreatedAtGreaterThanEqual(
				1L, Instant.parse("2026-11-28T15:00:00Z"))).willReturn(9L, 10L);

			assertThatCode(() -> service.validateDailyLimit(1L, 37.5, 128.5, TONIGHT)).doesNotThrowAnyException();
			assertThatThrownBy(() -> service.validateDailyLimit(1L, 37.5, 128.5, TONIGHT))
				.isInstanceOf(ReportException.class)
				.extracting(e -> ((ReportException) e).getErrorCode())
				.isEqualTo(ReportErrorCode.DAILY_PLACE_REPORT_LIMIT);
		}

		@Test
		@DisplayName("같은 밤 1km 안의 내 후기를 고쳐 쓰는 것이면 세지 않는다")
		void samePlace() {
			Member member = Member.local("a@example.com", "pw", "별지기");
			ObservationReport existing = ObservationReport.at(member, 37.5, 128.5, false, null, TONIGHT,
				ReportOutcome.CLEAR, Set.of(), null, Instant.parse("2026-11-28T15:30:00Z"));
			given(repository.findAllByMember_IdAndSpotIsNullAndNightDate(1L, TONIGHT)).willReturn(List.of(existing));
			given(repository.countByMember_IdAndSpotIsNullAndCreatedAtGreaterThanEqual(any(), any())).willReturn(10L);

			assertThatCode(() -> service.validateDailyLimit(1L, 37.505, 128.5, TONIGHT)).doesNotThrowAnyException();
			assertThatThrownBy(() -> service.validateDailyLimit(1L, 37.52, 128.5, TONIGHT))
				.isInstanceOf(ReportException.class);
		}
	}

	private static ReportDomainService at(String instant) {
		return new ReportDomainService(null, Clock.fixed(Instant.parse(instant), ZoneOffset.UTC));
	}

	private static void assertOutOfRange(ReportDomainService service, LocalDate night) {
		assertThatThrownBy(() -> service.validateNight(night))
			.isInstanceOf(ReportException.class)
			.extracting(e -> ((ReportException) e).getErrorCode())
			.isEqualTo(ReportErrorCode.NIGHT_IN_FUTURE);
	}
}
