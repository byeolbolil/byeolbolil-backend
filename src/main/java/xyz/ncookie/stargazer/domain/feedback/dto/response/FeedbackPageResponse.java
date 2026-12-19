package xyz.ncookie.stargazer.domain.feedback.dto.response;

import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonRawValue;

import io.swagger.v3.oas.annotations.media.Schema;
import xyz.ncookie.stargazer.domain.feedback.entity.Feedback;
import xyz.ncookie.stargazer.global.time.NightDates;

@Schema(description = "관리자가 읽는 피드백 한 쪽. 새것부터다")
public record FeedbackPageResponse(
	int page,
	int size,
	boolean hasNext,
	List<Item> items
) {

	@JsonInclude(JsonInclude.Include.NON_NULL)
	@Schema(description = "피드백 한 건. 회원을 가리키는 값은 없다")
	public record Item(
		Long id,
		@Schema(description = "PLAN 또는 GENERAL")
		String type,
		@Schema(example = "2026-12-21T12:30:00+09:00")
		String createdAt,
		@Schema(description = "GENERAL의 갈래")
		String category,
		@Schema(description = "GENERAL을 남긴 화면의 경로")
		String path,
		@Schema(description = "PLAN의 계획 번호. 계획이나 회원이 지워졌으면 빠진다")
		Long planId,
		@Schema(description = "PLAN의 밤", example = "2026-12-20")
		String date,
		@Schema(description = "PLAN의 장소")
		Place place,
		Boolean went,
		Boolean matched,
		List<String> reasons,
		String missedReason,
		String comment,
		@Schema(description = "PLAN에 마지막으로 적어 둔 앱의 평가")
		Snapshot snapshot
	) {

		static Item of(Feedback feedback) {
			return new Item(
				feedback.getId(),
				feedback.getType().name(),
				format(feedback.getCreatedAt()),
				feedback.getCategory() != null ? feedback.getCategory().name() : null,
				feedback.getPath(),
				feedback.getPlanId(),
				feedback.getNightDate() != null ? feedback.getNightDate().toString() : null,
				feedback.getPlaceName() != null ? new Place(feedback.getPlaceType(), feedback.getSpotId(),
					feedback.getPlaceName(), feedback.getLatitude(), feedback.getLongitude()) : null,
				feedback.getWent(),
				feedback.getMatched(),
				feedback.reasonList().isEmpty() ? null : feedback.reasonList().stream().map(Enum::name).toList(),
				feedback.getMissedReason() != null ? feedback.getMissedReason().name() : null,
				feedback.getComment(),
				feedback.getSnapshotAt() != null ? new Snapshot(feedback.getSnapshotKind(), feedback.getSnapshotLevel(),
					format(feedback.getSnapshotAt()), feedback.getSnapshotJson()) : null
			);
		}
	}

	@JsonInclude(JsonInclude.Include.NON_NULL)
	public record Place(String type, Long spotId, String name, Double latitude, Double longitude) {
	}

	@JsonInclude(JsonInclude.Include.NON_NULL)
	public record Snapshot(
		@Schema(description = "CREATED, PLAN_CHANGED, PLAN_PREVIEW, PLAN_CONFIRM, DAY_OF")
		String kind,
		String level,
		String takenAt,
		@Schema(description = "그때의 밤 객체. /week의 nights[] 항목과 같은 모양이다")
		@JsonRawValue
		String night
	) {
	}

	public static FeedbackPageResponse of(int page, int size, boolean hasNext, List<Feedback> feedback) {
		return new FeedbackPageResponse(page, size, hasNext, feedback.stream().map(Item::of).toList());
	}

	private static String format(Instant instant) {
		return instant.atZone(NightDates.ZONE).format(DateTimeFormatter.ISO_OFFSET_DATE_TIME);
	}
}
