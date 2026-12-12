package xyz.ncookie.stargazer.mcp;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * /mcp로 들어오는 호출의 상한. 문헌이 아니라 운영상 정한 값이다(docs/decisions.md 2026-12-13 "MCP 서버").
 *
 * @param perClientPerMinute 한 주소가 1분에 부를 수 있는 수. 한 번에 이만큼까지 몰아서 부를 수 있다
 * @param globalPerMinute    모든 주소를 합쳐 1분에 부를 수 있는 수. 새 좌표마다 Open-Meteo를 한 번 부르므로 그 무료 한도를 지킨다
 * @param maxClients         주소별 통을 기억하는 최대 수. 넘치면 오래된 것부터 버린다
 */
@ConfigurationProperties(prefix = "mcp.rate-limit")
public record McpRateLimitProperties(int perClientPerMinute, int globalPerMinute, int maxClients) {
}
