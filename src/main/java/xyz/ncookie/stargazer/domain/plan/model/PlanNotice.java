package xyz.ncookie.stargazer.domain.plan.model;

import java.time.LocalDate;

/**
 * 계획 하나에 보낼 알림 한 건.
 */
public record PlanNotice(
	PlanNoticeKind kind,
	Long planId,
	LocalDate date,
	String title,
	String body
) {

	/** 누르면 여는 프론트의 경로 */
	public String url() {
		return "/plans/" + planId;
	}

	/** 기기에서 같은 계획의 알림이 앞의 것을 대신하게 하는 꼬리표 */
	public String tag() {
		return "plan-" + planId;
	}
}
