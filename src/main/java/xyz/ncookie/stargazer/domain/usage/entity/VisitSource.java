package xyz.ncookie.stargazer.domain.usage.entity;

import java.util.Locale;

import com.fasterxml.jackson.annotation.JsonCreator;

/**
 * 방문을 세는 출처. 이 목록에 있는 것만 받아서 집계 표에 아무 이름이나 쌓이지 않게 한다.
 */
public enum VisitSource {

	/** AI 비서가 MCP 도구 결과의 링크(?ref=mcp)로 연 화면 */
	MCP,

	/** 공유 버튼이 만든 주소(?ref=share) */
	SHARE,

	/** 카카오톡에 올린 글과 카드의 링크 */
	KAKAO,

	/** 인스타그램에 올린 글과 카드의 링크 */
	INSTA,

	/** 스레드에 올린 글과 카드의 링크 */
	THREADS,

	/** 네이버 블로그와 검색 결과에 올린 링크 */
	NAVER,

	/** 커뮤니티 카페에 올린 글의 링크 */
	CAFE;

	/** 대소문자를 가리지 않는다. 목록에 없는 값은 읽을 수 없는 본문으로 400이 된다 */
	@JsonCreator
	public static VisitSource from(String value) {
		if (value == null) {
			return null;
		}
		return valueOf(value.trim().toUpperCase(Locale.ROOT));
	}
}
