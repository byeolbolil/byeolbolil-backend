package xyz.ncookie.stargazer.domain.usage.entity;

/**
 * 하루 집계의 종류. 이름(name)이 무엇인지는 종류가 정한다.
 */
public enum UsageKind {

	/** 바깥 링크로 들어온 방문. 이름은 {@code 출처:도착 화면}이다(예: MCP:SPOT) */
	VISIT,

	/** MCP 도구 호출. 이름은 도구의 이름이다(예: recommend_stargazing_spots). 오류 결과도 센다 */
	MCP_TOOL,

	/** 화면 안에서 일어난 일. 이름은 {@link UsageEvent}의 이름이다(예: PLACE_OPEN) */
	EVENT
}
