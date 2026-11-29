package xyz.ncookie.stargazer.domain.report.entity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Set;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import xyz.ncookie.stargazer.domain.member.entity.Member;
import xyz.ncookie.stargazer.domain.spot.entity.ObservationSpot;

/**
 * 공개하지 않은 자리를 뭉개는 칸, 대략의 거리, 후기가 남에게 보이는 자리.
 */
class ReportLocationTest {

	private static final Instant NOW = Instant.parse("2026-11-28T12:00:00Z");
	private static final LocalDate NIGHT = LocalDate.of(2026, 11, 28);

	@Nested
	@DisplayName("칸의 가운데")
	class CellCenter {

		@Test
		@DisplayName("0.02도 칸의 가운데로 옮긴다")
		void center() {
			assertThat(ReportLocation.cellCenter(37.62633)).isEqualTo(37.63);
			assertThat(ReportLocation.cellCenter(128.73942)).isEqualTo(128.73);
		}

		@Test
		@DisplayName("칸의 경계는 위쪽 칸에 든다")
		void boundary() {
			assertThat(ReportLocation.cellCenter(37.64)).isEqualTo(37.65);
			assertThat(ReportLocation.cellCenter(37.6399)).isEqualTo(37.63);
		}

		@Test
		@DisplayName("음수 좌표도 아래쪽으로 내려 칸을 고른다")
		void negative() {
			assertThat(ReportLocation.cellCenter(-0.001)).isEqualTo(-0.01);
			assertThat(ReportLocation.cellCenter(-33.865)).isEqualTo(-33.87);
		}

		@Test
		@DisplayName("칸 안의 어느 점이든 가운데에서 위도로 0.01도(약 1.1km) 안이다")
		void withinHalfCell() {
			for (double lat = 37.0; lat < 37.1; lat += 0.0013) {
				assertThat(Math.abs(ReportLocation.cellCenter(lat) - lat)).isLessThanOrEqualTo(0.01 + 1e-9);
			}
		}
	}

	@Nested
	@DisplayName("대략의 거리")
	class Approx {

		@Test
		@DisplayName("1km 단위로 올리고 가장 가까워도 1km다")
		void ceil() {
			assertThat(ReportLocation.approxKm(0)).isEqualTo(1);
			assertThat(ReportLocation.approxKm(0.2)).isEqualTo(1);
			assertThat(ReportLocation.approxKm(1.0)).isEqualTo(1);
			assertThat(ReportLocation.approxKm(1.01)).isEqualTo(2);
			assertThat(ReportLocation.approxKm(4.99)).isEqualTo(5);
		}

		@Test
		@DisplayName("위도 1도는 약 111km다")
		void distance() {
			assertThat(ReportLocation.distanceKm(37, 128, 38, 128)).isCloseTo(111.2, within(0.1));
			assertThat(ReportLocation.distanceKm(37, 128, 37, 128)).isZero();
		}
	}

	@Nested
	@DisplayName("후기가 남에게 보이는 자리")
	class Shown {

		private final Member member = Member.local("a@example.com", "pw", "별지기");

		@Test
		@DisplayName("명소 후기는 명소 좌표이고 늘 보인다")
		void spotReport() {
			ObservationSpot spot = new ObservationSpot("강릉 안반데기", 37.62633, 128.73942);
			ObservationReport report = new ObservationReport(member, spot, NIGHT, ReportOutcome.CLEAR, Set.of(), null,
				NOW);

			assertThat(report.getShownLatitude()).isEqualTo(37.62633);
			assertThat(report.getShownLongitude()).isEqualTo(128.73942);
			assertThat(report.isLocationShown()).isTrue();
			assertThatThrownBy(() -> report.changeLocationPublic(true)).isInstanceOf(IllegalStateException.class);
			assertThatThrownBy(() -> report.moveTo(37, 128, null)).isInstanceOf(IllegalStateException.class);
		}

		@Test
		@DisplayName("공개하지 않은 좌표 후기는 칸의 가운데, 공개하면 정확한 좌표다")
		void coordinateReport() {
			ObservationReport report = ObservationReport.at(member, 37.62633, 128.73942, false, "강릉시 왕산면", NIGHT,
				ReportOutcome.CLEAR, Set.of(), null, NOW);

			assertThat(report.isLocationShown()).isFalse();
			assertThat(report.getShownLatitude()).isEqualTo(37.63);
			assertThat(report.getShownLongitude()).isEqualTo(128.73);
			assertThat(report.getLatitude()).isEqualTo(37.62633);

			report.changeLocationPublic(true);
			assertThat(report.getShownLatitude()).isEqualTo(37.62633);
			assertThat(report.getShownLongitude()).isEqualTo(128.73942);

			report.changeLocationPublic(false);
			report.moveTo(37.5, 128.5, null);
			assertThat(report.getShownLatitude()).isEqualTo(37.51);
			assertThat(report.getAreaName()).isNull();
		}

		@Test
		@DisplayName("신고로 위치를 거두면 공개했어도 칸의 가운데이고, 되돌리면 작성자가 고른 대로 돌아간다")
		void withheld() {
			ObservationReport report = ObservationReport.at(member, 37.62633, 128.73942, true, "강릉시 왕산면", NIGHT,
				ReportOutcome.CLEAR, Set.of(), null, NOW);

			report.withholdLocation();
			assertThat(report.isLocationShown()).isFalse();
			assertThat(report.getShownLatitude()).isEqualTo(37.63);

			// 거둔 동안에는 작성자가 다시 공개해도 보이지 않는다
			report.changeLocationPublic(true);
			report.moveTo(37.5, 128.5, null);
			assertThat(report.isLocationShown()).isFalse();
			assertThat(report.getShownLatitude()).isEqualTo(37.51);

			report.releaseLocation();
			assertThat(report.isLocationShown()).isTrue();
			assertThat(report.getShownLatitude()).isEqualTo(37.5);
		}

		@Test
		@DisplayName("명소 후기는 거둘 것이 없다")
		void spotReportNotWithheld() {
			ObservationSpot spot = new ObservationSpot("강릉 안반데기", 37.62633, 128.73942);
			ObservationReport report = new ObservationReport(member, spot, NIGHT, ReportOutcome.CLEAR, Set.of(), null,
				NOW);

			report.withholdLocation();
			assertThat(report.isLocationShown()).isTrue();
			assertThat(report.getShownLatitude()).isEqualTo(37.62633);
		}
	}
}
