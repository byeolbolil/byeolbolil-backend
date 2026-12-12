package xyz.ncookie.stargazer.domain.recommend.model;

/**
 * 그날 밤 그 장소를 얼마나 권하는지. 화면에서는 별 0~3개로 보여준다.
 * 선언 순서가 낮은 등급에서 높은 등급 순이다.
 */
public enum RecommendationLevel {

	NO("별 보기 어려워요"),
	MAYBE("별 보기 아쉬워요"),
	GOOD("별 보기 좋아요"),
	STRONG("별 보기 아주 좋아요");

	/** 화면과 알림, MCP 도구가 함께 쓰는 등급의 이름 */
	private final String label;

	RecommendationLevel(String label) {
		this.label = label;
	}

	public String label() {
		return label;
	}

	/** 한 단계 낮춘다. 맑은 시간이 있는 밤은 MAYBE 아래로 내리지 않는다. */
	public RecommendationLevel loweredOnce() {
		return (this.ordinal() <= MAYBE.ordinal()) ? this : values()[this.ordinal() - 1];
	}

	public boolean isAbove(RecommendationLevel other) {
		return this.ordinal() > other.ordinal();
	}
}
