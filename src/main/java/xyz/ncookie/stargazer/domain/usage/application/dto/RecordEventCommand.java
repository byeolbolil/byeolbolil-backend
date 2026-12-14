package xyz.ncookie.stargazer.domain.usage.application.dto;

import xyz.ncookie.stargazer.domain.usage.dto.request.RecordEventRequest;
import xyz.ncookie.stargazer.domain.usage.entity.UsageEvent;

public record RecordEventCommand(UsageEvent event) {

	public static RecordEventCommand from(RecordEventRequest request) {
		return new RecordEventCommand(request.name());
	}
}
