package xyz.ncookie.stargazer.domain.member.application;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.util.HexFormat;
import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import lombok.extern.slf4j.Slf4j;
import xyz.ncookie.stargazer.domain.member.domain.MemberDomainService;
import xyz.ncookie.stargazer.domain.member.entity.AuthProvider;
import xyz.ncookie.stargazer.domain.member.entity.Member;
import xyz.ncookie.stargazer.global.security.oauth.KakaoUnlinkVerifier;
import xyz.ncookie.stargazer.global.security.oauth.NaverUnlinkVerifier;
import xyz.ncookie.stargazer.global.security.redis.RefreshTokenRedisRepository;

/**
 * 제공자가 보내는 연결 해제 알림을 받는다. 요청을 검증한 뒤 그 회원을 연결 해제됨으로 표시하고 모든 기기에서 로그아웃시킨다.
 * 회원은 30일 뒤에 지운다(MemberApplicationService.purgeUnlinked).
 *
 * 검증을 통과한 뒤에는 우리 쪽 사정으로 실패를 돌려주지 않는다. 카카오는 사용자 정보가 없거나 오류가 나도 200으로
 * 답하라고 하고, 네이버는 실패한 요청을 다시 보내지 않는다. 그래서 없는 회원, 이미 표시한 회원, 이미 지운 회원, 저장 실패가
 * 모두 성공 응답으로 끝난다(docs/decisions.md 2026-12-15 "제공자에서 연결을 끊으면 30일 뒤에 지운다").
 */
@Slf4j
@Service
public class ProviderUnlinkApplicationService {

	private final KakaoUnlinkVerifier kakaoUnlinkVerifier;
	private final NaverUnlinkVerifier naverUnlinkVerifier;
	private final MemberDomainService memberDomainService;
	private final RefreshTokenRedisRepository refreshTokenRedisRepository;
	private final TransactionTemplate transactionTemplate;
	private final Clock clock;

	public ProviderUnlinkApplicationService(
		KakaoUnlinkVerifier kakaoUnlinkVerifier,
		NaverUnlinkVerifier naverUnlinkVerifier,
		MemberDomainService memberDomainService,
		RefreshTokenRedisRepository refreshTokenRedisRepository,
		PlatformTransactionManager transactionManager,
		Clock clock
	) {
		this.kakaoUnlinkVerifier = kakaoUnlinkVerifier;
		this.naverUnlinkVerifier = naverUnlinkVerifier;
		this.memberDomainService = memberDomainService;
		this.refreshTokenRedisRepository = refreshTokenRedisRepository;
		this.transactionTemplate = new TransactionTemplate(transactionManager);
		this.clock = clock;
	}

	/**
	 * 카카오 연결 해제 웹훅.
	 *
	 * @return 카카오가 보낸 요청으로 확인했으면 true. false면 401로 답한다
	 */
	public boolean receiveKakao(String authorization, String appId, String userId, String referrerType) {
		if (!kakaoUnlinkVerifier.isAuthentic(authorization, appId)) {
			log.warn("카카오 연결 해제 웹훅을 거절했다 (어드민 키 {})", kakaoUnlinkVerifier.isEnabled() ? "불일치" : "미설정");
			return false;
		}
		markUnlinked(AuthProvider.KAKAO, userId, referrerType);
		return true;
	}

	/** 네이버 연결 끊기 알림. 검증 결과에 따라 204, 400, 403으로 답한다 */
	public NaverUnlinkVerifier.Status receiveNaver(String clientId, String encryptUniqueId, String timestamp,
		String signature) {
		NaverUnlinkVerifier.Result result = naverUnlinkVerifier.verify(clientId, encryptUniqueId, timestamp, signature);
		if (result.status() != NaverUnlinkVerifier.Status.VERIFIED) {
			log.warn("네이버 연결 끊기 알림을 거절했다 ({})", result.status());
			return result.status();
		}
		markUnlinked(AuthProvider.NAVER, result.uniqueId(), null);
		return NaverUnlinkVerifier.Status.VERIFIED;
	}

	private void markUnlinked(AuthProvider provider, String providerId, String reason) {
		try {
			transactionTemplate.executeWithoutResult(status -> {
				Optional<Member> member = (providerId == null || providerId.isBlank())
					? Optional.empty()
					: memberDomainService.findByProvider(provider, providerId);
				if (member.isEmpty()) {
					// 식별자 자체는 남기지 않는다. 길이와 해시 앞부분만으로 우리가 저장한 값과 모양이 다른지(네이버) 가늠한다
					log.warn("{} 연결 해제 알림에 맞는 회원이 없다 (식별자 길이 {}, sha256 앞 8자 {})", provider,
						providerId == null ? 0 : providerId.length(), hashPrefix(providerId));
					return;
				}
				if (memberDomainService.markUnlinked(member.get(), clock.instant())) {
					refreshTokenRedisRepository.deleteAllOf(member.get().getId());
					log.info("회원 {}를 연결 해제됨으로 표시했다 ({}{})", member.get().getId(), provider,
						reason == null ? "" : ", " + reason);
				}
			});
		} catch (RuntimeException e) {
			log.error("{} 연결 해제 알림을 처리하지 못했다. 제공자에게는 성공으로 답한다", provider, e);
		}
	}

	private static String hashPrefix(String value) {
		if (value == null) {
			return "-";
		}
		try {
			byte[] digest = MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
			return HexFormat.of().formatHex(digest).substring(0, 8);
		} catch (NoSuchAlgorithmException e) {
			return "-";
		}
	}
}
