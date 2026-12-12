package xyz.ncookie.stargazer.domain.usage.dto.request;

import java.time.LocalDate;

import org.springframework.format.annotation.DateTimeFormat;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

@Schema(description = "하루 집계 조회 기간. 두 날짜를 모두 넣는다")
public record GetUsageRequest(

	@Schema(description = "첫날(yyyy-MM-dd)", example = "2026-12-13")
	@NotNull(message = "첫날을 보내야 합니다.")
	@DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
	LocalDate from,

	@Schema(description = "마지막 날(yyyy-MM-dd)", example = "2026-12-19")
	@NotNull(message = "마지막 날을 보내야 합니다.")
	@DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
	LocalDate to
) {
}
