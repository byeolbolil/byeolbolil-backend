package xyz.ncookie.stargazer.domain.recommend.model;

/**
 * 그날 밤 그 장소를 얼마나 권하는지. 화면에서는 별 0~3개로 보여준다.
 * 선언 순서가 낮은 등급에서 높은 등급 순이다.
 */
public enum RecommendationLevel {

	NO("별 보기 어려워요", 0),
	MAYBE("별 보기 아쉬워요", 1),
	GOOD("별 보기 좋아요", 2),
	STRONG("별 보기 아주 좋아요", 3);

	/** 별의 최대 수. 웹 화면은 등급을 별 세 개 가운데 몇 개로 그린다 */
	public static final int MAX_STARS = 3;

	/** 화면과 알림, MCP 도구가 함께 쓰는 등급의 이름 */
	private final String label;

	private final int stars;

	RecommendationLevel(String label, int stars) {
		this.label = label;
		this.stars = stars;
	}

	public String label() {
		return label;
	}

	/**
	 * 별 세 개 가운데 채우는 수. 웹 화면(프론트 lib/tonight/wording.ts의 levelStars)이 같은 눈금으로 그리고, NO는 별 대신
	 * 구름을 그린다. MCP 도구도 이 값으로 같은 눈금을 보여 줘서 대화의 답과 화면이 어긋나지 않게 한다.
	 */
	public int stars() {
		return stars;
	}

	/** 한 단계 낮춘다. 맑은 시간이 있는 밤은 MAYBE 아래로 내리지 않는다. */
	public RecommendationLevel loweredOnce() {
		return (this.ordinal() <= MAYBE.ordinal()) ? this : values()[this.ordinal() - 1];
	}

	public boolean isAbove(RecommendationLevel other) {
		return this.ordinal() > other.ordinal();
	}
}
