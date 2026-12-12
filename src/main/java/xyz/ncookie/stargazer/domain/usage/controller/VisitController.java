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
import xyz.ncookie.stargazer.domain.usage.application.dto.RecordVisitCommand;
import xyz.ncookie.stargazer.domain.usage.dto.request.RecordVisitRequest;

@Tag(name = "방문 세기", description = "바깥 링크로 들어온 방문을 날마다 센다")
@RestController
@RequestMapping("/api/v1/visits")
@RequiredArgsConstructor
public class VisitController {

	private final UsageApplicationService usageApplicationService;

	@Operation(
		summary = "방문 하나 세기",
		description = "?ref=mcp 같은 링크로 연 화면이 탭마다 한 번 보낸다. 날짜와 출처, 화면별 합계만 남기고 사람을 가리킬 값은 "
			+ "남기지 않는다. 세지 못해도 200이다. 인증 없이 쓸 수 있다."
	)
	@PostMapping
	public ResponseEntity<Void> record(@Valid @RequestBody RecordVisitRequest request) {
		usageApplicationService.recordVisit(RecordVisitCommand.from(request));
		return ResponseEntity.ok().build();
	}
}
