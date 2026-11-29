package xyz.ncookie.stargazer.domain.report.entity;

/**
 * 다녀온 밤의 수로 정하는 달 모양. 후기를 남길수록 달이 차오른다. 글자도 순위도 없이 모양 하나로만 보인다.
 * 기준은 정책값이고 근거 자료는 없다(docs/decisions.md 2026-11-29 "다녀온 밤의 달").
 */
public enum MoonStage {

	// 아직 다녀온 밤이 없다. 빈 달
	NEW(0),
	// 1밤부터. 초승달
	CRESCENT(1),
	// 5밤부터. 반달
	HALF(5),
	// 15밤부터. 볼록한 달
	GIBBOUS(15),
	// 30밤부터. 보름달
	FULL(30);

	private final int fromNights;

	MoonStage(int fromNights) {
		this.fromNights = fromNights;
	}

	public int fromNights() {
		return fromNights;
	}

	/** 다녀온 밤의 수에 맞는 단계. 음수는 0으로 본다 */
	public static MoonStage of(long nights) {
		MoonStage result = NEW;
		for (MoonStage stage : values()) {
			if (nights >= stage.fromNights) {
				result = stage;
			}
		}
		return result;
	}
}
