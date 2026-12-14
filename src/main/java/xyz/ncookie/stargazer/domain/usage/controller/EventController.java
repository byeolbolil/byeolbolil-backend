package xyz.ncookie.stargazer.domain.usage.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import xyz.ncookie.stargazer.domain.usage.application.UsageApplicationService;
import xyz.ncookie.stargazer.domain.usage.application.dto.RecordEventCommand;
import xyz.ncookie.stargazer.domain.usage.dto.request.RecordEventRequest;

@Tag(name = "화면 안의 일 세기", description = "화면에서 일어난 일을 이름별로 날마다 센다")
@RestController
@RequestMapping("/api/v1/events")
@RequiredArgsConstructor
public class EventController {

	private final UsageApplicationService usageApplicationService;

	@Operation(
		summary = "일 하나 세기",
		description = "장소를 열었다, 길 안내를 눌렀다 같은 일이 탭마다 한 번 보낸다. 날짜와 이름별 합계만 남기고 사람을 가리킬 "
			+ "값은 남기지 않는다. 세지 못해도 200이다. 인증 없이 쓸 수 있다."
	)
	@PostMapping
	public ResponseEntity<Void> record(@Valid @RequestBody RecordEventRequest request) {
		usageApplicationService.recordEvent(RecordEventCommand.from(request));
		return ResponseEntity.ok().build();
	}
}
