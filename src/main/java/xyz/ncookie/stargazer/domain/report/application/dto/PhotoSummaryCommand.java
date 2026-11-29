package xyz.ncookie.stargazer.domain.report.application.dto;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import xyz.ncookie.stargazer.domain.report.exception.ReportErrorCode;
import xyz.ncookie.stargazer.domain.report.exception.ReportException;

/** 사진을 받을 명소 번호들. 보낸 순서를 지키고 중복은 한 번만 둔다 */
public record PhotoSummaryCommand(List<Long> spotIds) {

	public static final int MAX_SPOTS = 50;

	/** 쉼표로 구분한 양의 정수 1개에서 50개(중복을 뺀 수). 아니면 400이다 */
	public static PhotoSummaryCommand from(String spotIds) {
		if (spotIds == null || spotIds.isBlank()) {
			throw new ReportException(ReportErrorCode.INVALID_SPOT_IDS, "spotIds가 비었습니다.");
		}
		Set<Long> ids = new LinkedHashSet<>();
		for (String token : spotIds.split(",", -1)) {
			long id;
			try {
				id = Long.parseLong(token.trim());
			} catch (NumberFormatException e) {
				throw new ReportException(ReportErrorCode.INVALID_SPOT_IDS, "숫자가 아닌 값: " + token);
			}
			if (id <= 0) {
				throw new ReportException(ReportErrorCode.INVALID_SPOT_IDS, "양수가 아닌 값: " + token);
			}
			ids.add(id);
			if (ids.size() > MAX_SPOTS) {
				throw new ReportException(ReportErrorCode.INVALID_SPOT_IDS, "명소가 " + MAX_SPOTS + "개를 넘었습니다.");
			}
		}
		return new PhotoSummaryCommand(List.copyOf(ids));
	}
}
