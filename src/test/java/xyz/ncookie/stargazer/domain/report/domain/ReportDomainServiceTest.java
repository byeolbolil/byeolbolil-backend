package xyz.ncookie.stargazer.domain.report.domain;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import xyz.ncookie.stargazer.domain.report.exception.ReportErrorCode;
import xyz.ncookie.stargazer.domain.report.exception.ReportException;

/**
 * 후기를 남길 수 있는 밤의 범위. 오늘 밤부터 7일 전 밤까지이고, 새벽 4시 전에는 지난 저녁에 시작한 밤이 오늘 밤이다.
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
		@DisplayName("7일 전 밤은 남길 수 있다")
		void sevenNightsAgo() {
			assertThatCode(() -> service.validateNight(TONIGHT.minusDays(7))).doesNotThrowAnyException();
		}

		@Test
		@DisplayName("8일 전 밤은 남길 수 없다")
		void eightNightsAgo() {
			assertOutOfRange(service, TONIGHT.minusDays(8));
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
			assertThatCode(() -> service.validateNight(TONIGHT.minusDays(7))).doesNotThrowAnyException();
			assertOutOfRange(service, TONIGHT.plusDays(1));
		}

		@Test
		@DisplayName("새벽 4시부터는 그날 저녁에 시작하는 밤이 오늘 밤이라 7일 전의 경계도 하루 밀린다")
		void atRollover() {
			ReportDomainService service = at("2026-11-28T19:00:00Z"); // 한국 시간 11-29 04:00

			assertThatCode(() -> service.validateNight(TONIGHT.plusDays(1))).doesNotThrowAnyException();
			assertOutOfRange(service, TONIGHT.minusDays(7));
		}
	}

	private static ReportDomainService at(String instant) {
		return new ReportDomainService(null, Clock.fixed(Instant.parse(instant), ZoneOffset.UTC));
	}

	private static void assertOutOfRange(ReportDomainService service, LocalDate night) {
		assertThatThrownBy(() -> service.validateNight(night))
			.isInstanceOf(ReportException.class)
			.extracting(e -> ((ReportException) e).getErrorCode())
			.isEqualTo(ReportErrorCode.NIGHT_OUT_OF_RANGE);
	}
}
