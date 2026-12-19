package xyz.ncookie.stargazer.domain.feedback.model;

import java.util.List;

import xyz.ncookie.stargazer.domain.feedback.entity.MismatchReason;
import xyz.ncookie.stargazer.domain.feedback.entity.MissedReason;

/**
 * 계획한 밤을 두고 한 답. 갔으면 앱과 같았는지와 다른 점을, 가지 않았으면 그 까닭을 고른다. 글은 따로 둔다.
 *
 * @param matched      갔을 때만. 앱이 말한 것과 같았는지
 * @param reasons      같지 않았을 때만. 하나 이상이다. 그 밖에는 빈 목록이다
 * @param missedReason 가지 않았을 때만
 * @param comment      글. 없으면 null
 */
public record PlanAnswer(
	boolean went,
	Boolean matched,
	List<MismatchReason> reasons,
	MissedReason missedReason,
	String comment
) {

	public PlanAnswer {
		reasons = reasons == null ? List.of() : List.copyOf(reasons);
	}
}
