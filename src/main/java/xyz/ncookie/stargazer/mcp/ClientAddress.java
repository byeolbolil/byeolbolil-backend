package xyz.ncookie.stargazer.mcp;

import java.net.InetAddress;
import java.net.UnknownHostException;

import jakarta.servlet.http.HttpServletRequest;

/**
 * 호출한 쪽의 주소. 앱은 Caddy 뒤의 도커 내부망에 있어서 연결 주소는 늘 Caddy의 사설 주소다. Caddy는 자기가 본 상대의
 * 주소를 X-Forwarded-For의 맨 끝에 적고, 상대가 보낸 X-Forwarded-For는 믿지 않는다(trusted_proxies를 정하지 않았다).
 * 그래서 연결이 사설망이나 이 기계에서 왔을 때만 그 헤더의 맨 끝 값을 쓴다. 맨 앞 값은 상대가 꾸밀 수 있어 쓰지 않는다.
 * 앱의 8080 포트는 밖으로 열려 있지 않으므로 사설망에서 오는 연결은 Caddy뿐이다.
 */
public final class ClientAddress {

	private ClientAddress() {
	}

	public static String of(HttpServletRequest request) {
		String remote = request.getRemoteAddr();
		String forwarded = request.getHeader("X-Forwarded-For");
		if (forwarded == null || forwarded.isBlank() || !isInternal(remote)) {
			return remote;
		}
		String[] hops = forwarded.split(",");
		String last = hops[hops.length - 1].trim();
		return last.isEmpty() ? remote : last;
	}

	/** 사설망, 이 기계, 링크 로컬 주소인지. getRemoteAddr()는 늘 IP 글자라 이름을 찾으러 나가지 않는다 */
	private static boolean isInternal(String address) {
		if (address == null) {
			return false;
		}
		try {
			InetAddress inet = InetAddress.getByName(address);
			return inet.isLoopbackAddress() || inet.isSiteLocalAddress() || inet.isLinkLocalAddress()
				|| isUniqueLocal(inet);
		} catch (UnknownHostException e) {
			return false;
		}
	}

	/** IPv6 고유 로컬 주소(fc00::/7). 도커가 IPv6 망을 쓰면 이 범위다 */
	private static boolean isUniqueLocal(InetAddress inet) {
		byte[] bytes = inet.getAddress();
		return bytes.length == 16 && (bytes[0] & 0xfe) == 0xfc;
	}
}
