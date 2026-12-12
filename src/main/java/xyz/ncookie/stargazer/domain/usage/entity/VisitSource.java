package xyz.ncookie.stargazer.domain.usage.entity;

import java.util.Locale;

import com.fasterxml.jackson.annotation.JsonCreator;

/**
 * 방문을 세는 출처. 이 목록에 있는 것만 받아서 집계 표에 아무 이름이나 쌓이지 않게 한다.
 */
public enum VisitSource {

	/** AI 비서가 MCP 도구 결과의 링크(?ref=mcp)로 연 화면 */
	MCP;

	/** 대소문자를 가리지 않는다. 목록에 없는 값은 읽을 수 없는 본문으로 400이 된다 */
	@JsonCreator
	public static VisitSource from(String value) {
		if (value == null) {
			return null;
		}
		return valueOf(value.trim().toUpperCase(Locale.ROOT));
	}
}
