package xyz.ncookie.stargazer.domain.usage.application.dto;

import xyz.ncookie.stargazer.domain.usage.dto.request.RecordVisitRequest;
import xyz.ncookie.stargazer.domain.usage.entity.VisitLanding;
import xyz.ncookie.stargazer.domain.usage.entity.VisitSource;

public record RecordVisitCommand(VisitSource source, VisitLanding landing) {

	public static RecordVisitCommand from(RecordVisitRequest request) {
		return new RecordVisitCommand(request.source(), request.landing());
	}

	/** 집계 표의 이름. 출처:화면 */
	public String usageName() {
		return source.name() + ":" + landing.name();
	}
}
