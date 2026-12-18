package xyz.ncookie.stargazer.domain.recommend.controller;

import java.time.LocalDate;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import xyz.ncookie.stargazer.domain.recommend.application.NightRecommendationApplicationService;
import xyz.ncookie.stargazer.domain.recommend.application.dto.GetDarkerPlacesCommand;
import xyz.ncookie.stargazer.domain.recommend.application.dto.GetMoonCalendarCommand;
import xyz.ncookie.stargazer.domain.recommend.application.dto.GetNightRecommendationCommand;
import xyz.ncookie.stargazer.domain.recommend.application.dto.GetSkyCommand;
import xyz.ncookie.stargazer.domain.recommend.application.dto.GetSkyEventsCommand;
import xyz.ncookie.stargazer.domain.recommend.application.dto.GetWeekOutlookCommand;
import xyz.ncookie.stargazer.domain.recommend.dto.request.GetDarkerPlacesRequest;
import xyz.ncookie.stargazer.domain.recommend.dto.request.GetMoonCalendarRequest;
import xyz.ncookie.stargazer.domain.recommend.dto.request.GetNightRecommendationRequest;
import xyz.ncookie.stargazer.domain.recommend.dto.request.GetSkyEventsRequest;
import xyz.ncookie.stargazer.domain.recommend.dto.request.GetSkyRequest;
import xyz.ncookie.stargazer.domain.recommend.dto.request.GetWeekOutlookRequest;
import xyz.ncookie.stargazer.domain.recommend.dto.response.DarkerPlacesResponse;
import xyz.ncookie.stargazer.domain.recommend.dto.response.MoonCalendarResponse;
import xyz.ncookie.stargazer.domain.recommend.dto.response.NightRecommendationResponse;
import xyz.ncookie.stargazer.domain.recommend.dto.response.NightSummaryResponse;
import xyz.ncookie.stargazer.domain.recommend.dto.response.SkyEventsResponse;
import xyz.ncookie.stargazer.domain.recommend.dto.response.SkyResponse;
import xyz.ncookie.stargazer.domain.recommend.dto.response.WeekOutlookResponse;
import xyz.ncookie.stargazer.global.security.principal.MemberPrincipal;

@Tag(name = "밤 추천", description = "오늘 밤과 이번 주에 어디서 언제 별을 보기 좋은지 추천한다")
@RestController
@RequestMapping("/api/v1/recommendations")
@RequiredArgsConstructor
public class NightRecommendationController {

	private final NightRecommendationApplicationService nightRecommendationApplicationService;

	@Operation(
		summary = "오늘 밤 추천",
		description = "기본 추천 명소를 오늘 밤 좋은 순서로 돌려준다. 로그인했으면 내 장소도 함께 본다. "
			+ "새벽 4시 전에는 지난 저녁에 시작한 밤이 오늘 밤이다. 인증 없이 쓸 수 있다."
	)
	@GetMapping("/tonight")
	public NightRecommendationResponse getTonight(
		@AuthenticationPrincipal MemberPrincipal principal,
		@Valid @ModelAttribute GetNightRecommendationRequest request
	) {
		return nightRecommendationApplicationService.recommend(
			GetNightRecommendationCommand.from(memberIdOf(principal), null, request));
	}

	@Operation(
		summary = "날짜별 밤 추천",
		description = "date에 시작하는 밤의 추천을 돌려준다. 오늘 밤부터 7일 안의 날짜만 볼 수 있다. 인증 없이 쓸 수 있다."
	)
	@GetMapping("/nights/{date}")
	public NightRecommendationResponse getByDate(
		@AuthenticationPrincipal MemberPrincipal principal,
		@Parameter(description = "밤이 시작하는 날짜(yyyy-MM-dd)", example = "2026-11-24")
		@PathVariable @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
		@Valid @ModelAttribute GetNightRecommendationRequest request
	) {
		return nightRecommendationApplicationService.recommend(
			GetNightRecommendationCommand.from(memberIdOf(principal), date, request));
	}

	@Operation(
		summary = "밤마다 가장 좋은 등급",
		description = "오늘 밤부터 7일의 밤마다 후보 가운데 가장 좋은 등급을 돌려준다. 밤을 고르는 버튼에 그 밤이 "
			+ "얼마나 좋은지 미리 보여 주는 데 쓴다. 쿼리와 후보는 밤 추천과 같다. 인증 없이 쓸 수 있다."
	)
	@GetMapping("/nights")
	public NightSummaryResponse getNights(
		@AuthenticationPrincipal MemberPrincipal principal,
		@Valid @ModelAttribute GetNightRecommendationRequest request
	) {
		return nightRecommendationApplicationService.summarize(
			GetNightRecommendationCommand.from(memberIdOf(principal), null, request));
	}

	@Operation(
		summary = "한 장소의 이번 주 밤",
		description = "spotId로 고른 명소나 lat, lon으로 고른 위치의 오늘 밤부터 7일을 밤마다 평가해 돌려준다. "
			+ "둘 가운데 하나만 보낸다. 명소로 물으면 이름과 종류가 실리고 길이 막혀 있는 밤은 빠진다. "
			+ "없는 명소면 404다. 이동 시간은 보지 않는다. 인증 없이 쓸 수 있다."
	)
	@GetMapping("/week")
	public WeekOutlookResponse getWeek(@Valid @ModelAttribute GetWeekOutlookRequest request) {
		return nightRecommendationApplicationService.weekAt(GetWeekOutlookCommand.forLocation(request));
	}

	@Operation(
		summary = "한 좌표의 하늘 밝기",
		description = "lat, lon의 하늘 밝기와 등급, 둘레 1km가 밝은지를 돌려준다. 예보를 보지 않아 가볍다. "
			+ "한국 둘레 밖은 세계 자료 조각을 받아 읽고 supported가 false다. 세계 자료도 없는 곳이면 400, 조각을 받지 "
			+ "못하면 503이다. 인증 없이 쓸 수 있다."
	)
	@GetMapping("/sky")
	public SkyResponse getSky(@Valid @ModelAttribute GetSkyRequest request) {
		return nightRecommendationApplicationService.skyAt(GetSkyCommand.from(request));
	}

	@Operation(
		summary = "더 어두운 가까운 곳 (실험)",
		description = "lat, lon보다 뚜렷하게 어두우면서 차로 닿을 수 있는 곳을 가까운 거리 구간부터 돌려준다. "
			+ "찾는 범위 radiusKm(10~200, 기본 100)의 1/10, 1/4, 1/2, 전체를 구간으로 나눠 구간마다 가장 어두운 곳을 "
			+ "하나씩 고르므로 많아야 네 곳이고, 뒤로 갈수록 멀고 어둡다. 범위가 100이면 10, 25, 50, 100km 구간이다. "
			+ "OpenStreetMap의 도로에서 찾은 자리라 사람이 확인한 명소가 아니다. 예보는 보지 않는다. "
			+ "자료가 있는 범위(한국 둘레) 밖이면 400이다. 인증 없이 쓸 수 있다."
	)
	@GetMapping("/darker")
	public DarkerPlacesResponse getDarkerPlaces(@Valid @ModelAttribute GetDarkerPlacesRequest request) {
		return nightRecommendationApplicationService.darkerPlacesAt(GetDarkerPlacesCommand.from(request));
	}

	@Operation(
		summary = "한 좌표의 달력",
		description = "lat, lon에서 본 오늘 밤부터 6주의 달 모양, 뜨고 지는 시각, 달 없이 어두운 시간을 돌려준다. "
			+ "예보를 보지 않아 날씨가 닿지 않는 날도 있다. 인증 없이 쓸 수 있다."
	)
	@GetMapping("/moon")
	public MoonCalendarResponse getMoon(@Valid @ModelAttribute GetMoonCalendarRequest request) {
		return nightRecommendationApplicationService.moonCalendarAt(GetMoonCalendarCommand.from(request));
	}

	@Operation(
		summary = "다가오는 천문 현상",
		description = "오늘 밤부터 다가오는 유성우와 월식을 보라고 권하는 밤의 날짜순으로 돌려준다. lat, lon을 보내면 그 자리에서 "
			+ "복사점이나 월식이 보이는 구간과 그 밤의 달을 함께 준다. 예보를 보지 않는다. 인증 없이 쓸 수 있다."
	)
	@GetMapping("/events")
	public SkyEventsResponse getEvents(@Valid @ModelAttribute GetSkyEventsRequest request) {
		return nightRecommendationApplicationService.eventsAt(GetSkyEventsCommand.from(request));
	}

	@Operation(
		summary = "내 장소의 이번 주 밤",
		description = "저장한 장소마다 오늘 밤부터 7일을 평가해 돌려준다. lat, lon은 쓰지 않는다. "
			+ "로그인하지 않았으면 장소가 없는 응답이 온다."
	)
	@GetMapping("/week/mine")
	public WeekOutlookResponse getMyWeek(
		@AuthenticationPrincipal MemberPrincipal principal,
		@Valid @ModelAttribute GetWeekOutlookRequest request
	) {
		return nightRecommendationApplicationService.weekOfMyPlaces(
			GetWeekOutlookCommand.forMember(memberIdOf(principal), request));
	}

	private static Long memberIdOf(MemberPrincipal principal) {
		return (principal != null) ? principal.getMemberId() : null;
	}
}
