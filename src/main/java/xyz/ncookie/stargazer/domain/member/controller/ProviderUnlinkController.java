package xyz.ncookie.stargazer.domain.member.controller;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RequestParam;

import io.swagger.v3.oas.annotations.Hidden;
import lombok.RequiredArgsConstructor;
import xyz.ncookie.stargazer.domain.member.application.ProviderUnlinkApplicationService;

/**
 * 제공자가 보내는 연결 해제 알림을 받는 주소. 앱이 부르는 API가 아니라 카카오와 네이버의 개발자 콘솔에 등록하는 주소다.
 * 제공자가 정한 응답을 그대로 돌려줘야 해서 @RestController가 아니다. 공통 응답 봉투(ResponseBodyWrapper)를 씌우지 않고,
 * 값이 빠져도 예외 처리기로 넘기지 않고 여기서 상태 코드를 정한다. 앱 클라이언트용 문서(OpenAPI)에도 싣지 않는다.
 */
@Hidden
@Controller
@RequiredArgsConstructor
@RequestMapping("/api/v1/provider-unlink")
public class ProviderUnlinkController {

	private final ProviderUnlinkApplicationService providerUnlinkApplicationService;

	/**
	 * 카카오 연결 해제 웹훅. GET이면 쿼리, POST면 폼 본문으로 온다. 확인한 요청에는 회원이 없어도 200으로 답한다
	 * (https://developers.kakao.com/docs/latest/ko/kakaologin/callback "연결 해제 웹훅").
	 */
	@RequestMapping(value = "/kakao", method = {RequestMethod.GET, RequestMethod.POST})
	public ResponseEntity<Void> kakao(
		@RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
		@RequestParam(value = "app_id", required = false) String appId,
		@RequestParam(value = "user_id", required = false) String userId,
		@RequestParam(value = "referrer_type", required = false) String referrerType
	) {
		boolean accepted = providerUnlinkApplicationService.receiveKakao(authorization, appId, userId, referrerType);
		return ResponseEntity.status(accepted ? HttpStatus.OK : HttpStatus.UNAUTHORIZED).build();
	}

	/**
	 * 네이버 로그인 연결 끊기 알림. 성공은 본문 없는 204다(네이버 로그인 개발가이드 4.4.1).
	 */
	@PostMapping("/naver")
	public ResponseEntity<Void> naver(
		@RequestParam(value = "clientId", required = false) String clientId,
		@RequestParam(value = "encryptUniqueId", required = false) String encryptUniqueId,
		@RequestParam(value = "timestamp", required = false) String timestamp,
		@RequestParam(value = "signature", required = false) String signature
	) {
		HttpStatus status = switch (providerUnlinkApplicationService.receiveNaver(clientId, encryptUniqueId, timestamp,
			signature)) {
			case VERIFIED -> HttpStatus.NO_CONTENT;
			case BAD_REQUEST -> HttpStatus.BAD_REQUEST;
			case FORBIDDEN -> HttpStatus.FORBIDDEN;
		};
		return ResponseEntity.status(status).build();
	}
}
