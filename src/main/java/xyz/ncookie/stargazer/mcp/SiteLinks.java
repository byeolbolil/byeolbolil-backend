package xyz.ncookie.stargazer.mcp;

import java.time.LocalDate;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import xyz.ncookie.stargazer.global.web.SitePaths;

/**
 * MCP 도구의 결과에 싣는 웹 화면 주소. 예보는 바뀌므로 모델이 답에 이 주소를 붙여, 사람이 최신 예보와 지도, 구름 흐름,
 * 길찾기를 화면에서 보게 한다. 어디서 들어왔는지 세려고 {@code ref=mcp}를 붙인다.
 */
@Component
public class SiteLinks {

	static final String REF = "?ref=mcp";

	private final String baseUrl;

	/** 로그인 뒤 돌아가는 웹 화면의 주소를 그대로 쓴다. 운영에서는 https://www.byeolbolil.com 이다 */
	public SiteLinks(@Value("${client.redirect-base-url}") String baseUrl) {
		this.baseUrl = baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
	}

	public String home() {
		return baseUrl + "/" + REF;
	}

	/** @param date 밤을 고르지 않으면 null */
	public String spot(long spotId, LocalDate date) {
		return baseUrl + SitePaths.spot(spotId, date) + REF;
	}

	/** @param date 밤을 고르지 않으면 null */
	public String point(double latitude, double longitude, LocalDate date) {
		return baseUrl + SitePaths.point(latitude, longitude, date) + REF;
	}
}
