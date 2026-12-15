package xyz.ncookie.stargazer.global.security.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.Map;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.json.AbstractJsonContentAssert;

import xyz.ncookie.stargazer.domain.bookmark.repository.BookmarkRepository;
import xyz.ncookie.stargazer.domain.member.application.MemberApplicationService;
import xyz.ncookie.stargazer.domain.member.domain.MemberDomainService;
import xyz.ncookie.stargazer.domain.member.entity.AuthProvider;
import xyz.ncookie.stargazer.domain.member.entity.Member;
import xyz.ncookie.stargazer.domain.member.repository.MemberRepository;
import xyz.ncookie.stargazer.domain.report.repository.ObservationReportRepository;
import xyz.ncookie.stargazer.global.security.jwt.JwtTokenProvider;
import xyz.ncookie.stargazer.global.security.oauth.GoogleOAuth2UserInfo;
import xyz.ncookie.stargazer.global.security.oauth.KakaoOAuth2UserInfo;
import xyz.ncookie.stargazer.global.security.oauth.NaverOAuth2UserInfo;
import xyz.ncookie.stargazer.global.security.oauth.OAuth2UserInfo;
import xyz.ncookie.stargazer.support.IntegrationTestSupport;

/**
 * 소셜 가입의 기본 닉네임과, 닉네임을 바꾼 뒤 다시 로그인해도 바꾼 닉네임이 남는지 고정한다.
 * 회원은 제공자와 제공자 ID로 찾고, 이메일이 같아도 다른 제공자의 회원과 합치지 않는다.
 * 제공자에서 연결을 끊었던 회원(연결 해제됨)은 다시 로그인하면 되살아난다.
 * 제공자의 사용자 정보 호출은 건너뛰고, 그 결과로 회원을 찾거나 가입시키는 부분만 본다.
 */
class CustomOAuth2UserServiceTest extends IntegrationTestSupport {

	private static final OAuth2UserInfo GOOGLE_USER = new GoogleOAuth2UserInfo(Map.of(
		"sub", "google-123",
		"email", "gildong@example.com",
		"name", "홍길동"
	));

	private static final OAuth2UserInfo KAKAO_USER = new KakaoOAuth2UserInfo(Map.of(
		"id", 4001L, "kakao_account", Map.of()));

	@Autowired
	private MemberRepository memberRepository;

	@Autowired
	private ObservationReportRepository reportRepository;

	@Autowired
	private JwtTokenProvider jwtTokenProvider;

	@Autowired
	private BookmarkRepository bookmarkRepository;

	@Autowired
	private MemberDomainService memberDomainService;

	@Autowired
	private MemberApplicationService memberApplicationService;

	private CustomOAuth2UserService customOAuth2UserService;

	@BeforeEach
	void setUp() {
		reportRepository.deleteAllInBatch();
		bookmarkRepository.deleteAllInBatch();
		memberRepository.deleteAllInBatch();
		// 빈은 트랜잭션 프록시라 패키지 안 메서드를 부르면 대상 객체에 닿지 않을 수 있다. 저장소만 같은 것을 쓴다.
		customOAuth2UserService = new CustomOAuth2UserService(memberRepository, memberDomainService, memberApplicationService);
	}

	/** 다른 테스트가 회원을 지울 때 후기가 남아 있으면 외래 키에 걸린다 */
	@AfterEach
	void tearDown() {
		reportRepository.deleteAllInBatch();
	}

	private AbstractJsonContentAssert<?> recentFeed() {
		return assertThat(mvc.get().uri("/api/v1/reports/recent").exchange()).hasStatusOk().bodyJson();
	}

	@Test
	@DisplayName("처음 들어오면 제공자가 준 이름(대개 실명) 대신 별지기와 숫자 네 자리로 된 기본 닉네임으로 가입하고, 가입했다고 알린다")
	void firstLoginGetsDefaultNickname() {
		CustomOAuth2UserService.Registration registration =
			customOAuth2UserService.findOrRegister(AuthProvider.GOOGLE, GOOGLE_USER);

		assertThat(registration.created()).isTrue();
		assertThat(registration.member().getNickname()).matches("별지기\\d{4}").isNotEqualTo("홍길동");
	}

	@Test
	@DisplayName("소셜 가입도 로그인 버튼 아래의 고지를 보고 누른 것이라 약관 동의를 남긴다")
	void firstLoginRecordsTerms() {
		Member member = customOAuth2UserService.findOrRegister(AuthProvider.GOOGLE, GOOGLE_USER).member();

		assertThat(member.getTermsVersion()).isEqualTo(Member.TERMS_VERSION);
		assertThat(member.getTermsAgreedAt()).isNotNull();
	}

	@Test
	@DisplayName("기본 닉네임은 이미 있는 닉네임과 겹치지 않는다")
	void defaultNicknamesDoNotCollide() {
		for (int i = 0; i < 30; i++) {
			customOAuth2UserService.findOrRegister(AuthProvider.GOOGLE, new GoogleOAuth2UserInfo(Map.of(
				"sub", "google-" + i, "email", i + "@example.com", "name", "홍길동")));
		}

		assertThat(memberRepository.findAll()).extracting(Member::getNickname).doesNotHaveDuplicates();
	}

	@Test
	@DisplayName("닉네임을 바꾼 뒤 다시 로그인해도 제공자의 이름으로 돌아가지 않는다")
	void reloginKeepsChangedNickname() {
		Member member = customOAuth2UserService.findOrRegister(AuthProvider.GOOGLE, GOOGLE_USER).member();
		member.changeNickname("밤하늘 산책");
		memberRepository.save(member);

		CustomOAuth2UserService.Registration again = customOAuth2UserService.findOrRegister(AuthProvider.GOOGLE, GOOGLE_USER);

		assertThat(again.created()).isFalse();
		assertThat(again.member().getId()).isEqualTo(member.getId());
		assertThat(memberRepository.findById(member.getId())).get()
			.extracting(Member::getNickname).isEqualTo("밤하늘 산책");
		assertThat(memberRepository.count()).isEqualTo(1);
	}

	@Test
	@DisplayName("다른 제공자에 같은 이메일로 가입한 사람이 있어도 새 회원으로 가입한다")
	void sameEmailOtherProvider() {
		Member google = customOAuth2UserService.findOrRegister(AuthProvider.GOOGLE, GOOGLE_USER).member();

		CustomOAuth2UserService.Registration naver = customOAuth2UserService.findOrRegister(AuthProvider.NAVER,
			new NaverOAuth2UserInfo(Map.of("response", Map.of("id", "naver-1", "email", "gildong@example.com"))));

		assertThat(naver.created()).isTrue();
		assertThat(naver.member().getId()).isNotEqualTo(google.getId());
		assertThat(memberRepository.count()).isEqualTo(2);
	}

	@Test
	@DisplayName("제공자에서 연결을 끊었던 회원이 다시 로그인하면 표시를 지우고 같은 회원으로 이어진다. 가렸던 후기가 다시 보인다")
	void relinkRevivesUnlinkedMember() {
		clock.setTo(Instant.parse("2026-11-28T12:00:00Z"));
		Member member = customOAuth2UserService.findOrRegister(AuthProvider.KAKAO, KAKAO_USER).member();
		assertThat(mvc.put().uri("/api/v1/spots/1/reports/2026-11-27")
			.header("Authorization", "Bearer " + jwtTokenProvider.createAccessToken(member.getId()))
			.contentType(MediaType.APPLICATION_JSON)
			.content("{ \"outcome\": \"CLEAR\" }")
			.exchange()).hasStatusOk();
		member.markUnlinked(clock.instant());
		memberRepository.save(member);
		recentFeed().extractingPath("$.data.reports").asArray().isEmpty();

		CustomOAuth2UserService.Registration again = customOAuth2UserService.findOrRegister(AuthProvider.KAKAO, KAKAO_USER);

		assertThat(again.created()).isFalse();
		assertThat(again.member().getId()).isEqualTo(member.getId());
		assertThat(memberRepository.findById(member.getId())).get().extracting(Member::isUnlinked).isEqualTo(false);
		recentFeed().extractingPath("$.data.reports[0].memberId").isEqualTo(member.getId().intValue());
	}

	@Test
	@DisplayName("카카오가 이메일을 주지 않아도 가입한다")
	void kakaoWithoutEmail() {
		CustomOAuth2UserService.Registration registration = customOAuth2UserService.findOrRegister(AuthProvider.KAKAO,
			new KakaoOAuth2UserInfo(Map.of("id", 1234L, "kakao_account", Map.of())));

		assertThat(registration.created()).isTrue();
		assertThat(memberRepository.findById(registration.member().getId())).get()
			.extracting(Member::getEmail).isNull();
	}
}
