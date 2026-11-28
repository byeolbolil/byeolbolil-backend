package xyz.ncookie.stargazer.domain.alert.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "VAPID 공개키. 브라우저의 pushManager.subscribe()에 applicationServerKey로 넘긴다")
public record PushKeyResponse(

	@Schema(description = "base64url로 적은 P-256 공개키(65바이트)",
		example = "BDaFzzJ0iulXEi7ADj4bfzX2wNVniLr-v5qZv3gR3B41czBa_3UFjETDDnyqiexryMuMI6RoAtdDYlsU6bje-wI")
	String publicKey
) {
}
