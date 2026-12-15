package xyz.ncookie.stargazer.domain.media.controller;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.stream.IntStream;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

import com.jayway.jsonpath.JsonPath;

import xyz.ncookie.stargazer.domain.bookmark.repository.BookmarkRepository;
import xyz.ncookie.stargazer.domain.gear.repository.GearSetRepository;
import xyz.ncookie.stargazer.domain.media.application.MediaApplicationService;
import xyz.ncookie.stargazer.domain.media.entity.MediaKind;
import xyz.ncookie.stargazer.domain.media.application.dto.CreateMediaUploadCommand;
import xyz.ncookie.stargazer.domain.media.entity.MediaUploadGrant;
import xyz.ncookie.stargazer.domain.media.entity.ReportMedia;
import xyz.ncookie.stargazer.domain.media.exception.MediaException;
import xyz.ncookie.stargazer.domain.media.repository.MediaUploadGrantRepository;
import xyz.ncookie.stargazer.domain.media.repository.ReportMediaFlagRepository;
import xyz.ncookie.stargazer.domain.media.repository.ReportMediaRepository;
import xyz.ncookie.stargazer.domain.member.entity.Member;
import xyz.ncookie.stargazer.domain.member.entity.Role;
import xyz.ncookie.stargazer.domain.member.repository.MemberRepository;
import xyz.ncookie.stargazer.domain.report.repository.ObservationReportRepository;
import xyz.ncookie.stargazer.global.security.jwt.JwtTokenProvider;
import xyz.ncookie.stargazer.support.FakeMediaStorage;
import xyz.ncookie.stargazer.support.IntegrationTestSupport;

/**
 * 후기 사진과 영상 API의 응답과 규칙을 고정한다. 저장소는 FakeMediaStorage라서 R2를 부르지 않는다.
 *
 * 지금은 한국 시간 2026-11-28 21:00이라 오늘 밤은 11-28이고, 오늘 자정은 2026-11-27T15:00Z다.
 * 1번은 열린 관측지인 강릉 안반데기다(data.sql).
 */
class MediaApiTest extends IntegrationTestSupport {

	private static final long ANBANDEGI = 1;
	private static final String NIGHT = "2026-11-27";
	private static final String PASSWORD = "password1234";
	private static final long PHOTO_SIZE = 1_843_200;
	private static final long THUMB_SIZE = 61_440;

	@Autowired
	private MemberRepository memberRepository;

	@Autowired
	private BookmarkRepository bookmarkRepository;

	@Autowired
	private ObservationReportRepository reportRepository;

	@Autowired
	private ReportMediaRepository mediaRepository;

	@Autowired
	private ReportMediaFlagRepository flagRepository;

	@Autowired
	private GearSetRepository gearSetRepository;

	@Autowired
	private MediaUploadGrantRepository grantRepository;

	@Autowired
	private MediaApplicationService mediaApplicationService;

	@Autowired
	private JwtTokenProvider jwtTokenProvider;

	@Autowired
	private PasswordEncoder passwordEncoder;

	private Member member;
	private Member stranger;

	@BeforeEach
	void setUp() {
		clearTables();
		member = memberRepository.save(Member.local("photo@example.com", passwordEncoder.encode(PASSWORD), "별지기"));
		stranger = memberRepository.save(Member.local("photo-stranger@example.com", "password", "지나가는 사람"));
		clock.setTo(Instant.parse("2026-11-28T12:00:00Z"));
	}

	/** 다른 테스트가 회원과 후기를 지울 때 사진이 남아 있으면 외래 키에 걸린다 */
	@AfterEach
	void tearDown() {
		clearTables();
	}

	private void clearTables() {
		flagRepository.deleteAllInBatch();
		mediaRepository.deleteAllInBatch();
		grantRepository.deleteAllInBatch();
		gearSetRepository.deleteAllInBatch();
		reportRepository.deleteAllInBatch();
		bookmarkRepository.deleteAllInBatch();
		memberRepository.deleteAllInBatch();
	}

	@Nested
	@DisplayName("POST /api/v1/spots/{spotId}/reports/{nightDate}/media")
	class CreateUpload {

		@Test
		@DisplayName("로그인하지 않으면 401이다")
		void requiresLogin() {
			assertThat(mvc.post().uri("/api/v1/spots/1/reports/" + NIGHT + "/media")
				.contentType(MediaType.APPLICATION_JSON).content(photo(null)).exchange()).hasStatus(401);
		}

		@Test
		@DisplayName("그 밤에 남긴 후기가 없으면 404다. 후기 없이 사진만 올리지 않는다")
		void requiresReport() {
			assertThat(upload(member, photo(null))).hasStatus(404).bodyJson()
				.extractingPath("$.message").isEqualTo("그날 밤에 남긴 후기가 없습니다.");
		}

		@Test
		@DisplayName("업로드 주소 둘을 준다. 사진은 JPEG, 작은 사진도 JPEG로 서명하고 15분 뒤 만료된다")
		void returnsUploadUrls() {
			putReport(member, null);

			MvcTestResult result = upload(member, photo(null));

			assertThat(result).hasStatusOk().bodyJson().isLenientlyEqualTo("""
				{ "data": { "contentType": "image/jpeg", "expiresAt": "2026-11-28T12:15:00Z" } }
				""");
			String main = read(result, "$.data.uploadUrl");
			String thumb = read(result, "$.data.thumbUploadUrl");
			assertThat(main).matches("https://upload\\.fake-r2\\.test/reports/\\d+/[0-9a-f-]{36}\\.jpg\\?type=image/jpeg&length=1843200");
			assertThat(thumb).matches("https://upload\\.fake-r2\\.test/reports/\\d+/[0-9a-f-]{36}-s\\.jpg\\?type=image/jpeg&length=61440");
		}

		@Test
		@DisplayName("영상은 MOV를 .mov로 받고 첫 화면은 JPEG다")
		void videoUpload() {
			putReport(member, null);

			MvcTestResult result = upload(member, video("video/quicktime", 12.5));

			assertThat(read(result, "$.data.uploadUrl")).contains(".mov?type=video/quicktime&length=");
			assertThat(read(result, "$.data.thumbUploadUrl")).contains("-s.jpg?type=image/jpeg");
		}

		@Test
		@DisplayName("형식, 크기, 길이가 맞지 않으면 400이다")
		void validatesFile() {
			putReport(member, null);

			assertThat(upload(member, photo(null).replace("image/jpeg", "image/png"))).hasStatus(400).bodyJson()
				.extractingPath("$.message").isEqualTo("사진은 JPEG, 영상은 MP4나 MOV만 올릴 수 있어요.");
			assertThat(upload(member, photo(null).replace("1843200", String.valueOf(3L * 1024 * 1024 + 1))))
				.hasStatus(400).bodyJson().extractingPath("$.message")
				.isEqualTo("사진은 한 장 3MB, 영상은 50MB까지 올릴 수 있어요.");
			assertThat(upload(member, video("video/mp4", 31.0))).hasStatus(400).bodyJson()
				.extractingPath("$.message").isEqualTo("영상은 30초까지 올릴 수 있어요.");
			assertThat(upload(member, "{ \"kind\": \"PHOTO\" }")).hasStatus(400);
		}

		@Test
		@DisplayName("후기 하나에 사진과 영상을 합쳐 20개까지다. 올리는 중인 것도 센다")
		void limitsPerReport() {
			putReport(member, null);
			for (int i = 0; i < 19; i++) {
				assertThat(upload(member, photo(null))).hasStatusOk();
			}
			assertThat(upload(member, video("video/mp4", 10.0))).hasStatusOk();

			assertThat(upload(member, photo(null))).hasStatus(400).bodyJson().extractingPath("$.message")
				.isEqualTo("후기 하나에 사진과 영상은 합쳐서 20개까지예요.");
		}

		@Test
		@DisplayName("한 사람이 오늘(한국 시간 자정부터) 사진 60장을 올렸으면 429다. 어제 올린 것은 세지 않는다")
		void dailyPhotoLimit() {
			saveGrants(member, MediaKind.PHOTO, 5, Instant.parse("2026-11-27T14:59:59Z"));
			saveGrants(member, MediaKind.PHOTO, 59, Instant.parse("2026-11-27T15:00:00Z"));
			putReport(member, "2026-11-26", null);

			assertThat(upload(member, "2026-11-26", photo(null))).hasStatusOk();
			assertThat(upload(member, "2026-11-26", photo(null))).hasStatus(429).bodyJson()
				.extractingPath("$.message").isEqualTo("사진은 하루 60장까지 올릴 수 있어요.");
			// 사진과 영상은 따로 센다
			assertThat(upload(member, "2026-11-26", video("video/mp4", 5.0))).hasStatusOk();
		}

		@Test
		@DisplayName("지운 사진도 하루 개수에 든다. 올렸다 지우기를 되풀이해 한도를 넘기지 못한다")
		void deletedCountsTowardDailyLimit() {
			saveGrants(member, MediaKind.PHOTO, 59, clock.instant());
			putReport(member, null);
			long id = mediaIdOf(upload(member, photo(null)));
			assertThat(mvc.delete().uri("/api/v1/media/" + id).header("Authorization", bearer(member)).exchange())
				.hasStatusOk();

			assertThat(upload(member, photo(null))).hasStatus(429);
		}

		@Test
		@DisplayName("같은 후기에 동시에 스물네 번 요청해도 20개만 받는다. 회원 줄을 잠가 한 번에 하나씩 센다")
		void concurrentRequestsKeepSlots() throws Exception {
			putReport(member, null);
			CreateMediaUploadCommand command = new CreateMediaUploadCommand(member.getId(), null, ANBANDEGI,
				LocalDate.parse(NIGHT), MediaKind.PHOTO, "image/jpeg", PHOTO_SIZE, THUMB_SIZE, 2048, 1365, null,
				ReportMedia.ShotInfo.EMPTY, null);
			List<Callable<Boolean>> calls = IntStream.range(0, 24).<Callable<Boolean>>mapToObj(i -> () -> {
				try {
					mediaApplicationService.createUpload(command);
					return true;
				} catch (MediaException limited) {
					return false;
				}
			}).toList();
			ExecutorService pool = Executors.newFixedThreadPool(6);
			try {
				long accepted = 0;
				for (Future<Boolean> result : pool.invokeAll(calls)) {
					if (result.get()) {
						accepted++;
					}
				}
				assertThat(accepted).isEqualTo(20);
				assertThat(mediaRepository.count()).isEqualTo(20);
			} finally {
				pool.shutdownNow();
			}
		}

		@Test
		@DisplayName("영상은 하루 다섯 개까지다")
		void dailyVideoLimit() {
			saveGrants(member, MediaKind.VIDEO, 5, clock.instant());
			putReport(member, "2026-11-26", null);

			assertThat(upload(member, "2026-11-26", video("video/mp4", 5.0))).hasStatus(429).bodyJson()
				.extractingPath("$.message").isEqualTo("영상은 하루 5개까지 올릴 수 있어요.");
		}

		@Test
		@DisplayName("남의 장비 묶음을 고르면 403이다")
		void foreignGearSet() {
			putReport(member, null);
			long gear = createGear(stranger, "{ \"name\": \"남의 것\" }");

			assertThat(upload(member, photo(gear))).hasStatus(403);
		}

		@Test
		@DisplayName("저장소가 꺼져 있으면 503이다")
		void storageDisabled() {
			putReport(member, null);
			mediaStorage.setEnabled(false);

			assertThat(upload(member, photo(null))).hasStatus(503).bodyJson()
				.extractingPath("$.message").isEqualTo("지금은 사진을 올릴 수 없어요.");
		}
	}

	@Nested
	@DisplayName("POST /api/v1/reports/{reportId}/media")
	class CreateUploadByReportId {

		@Test
		@DisplayName("좌표 후기에도 사진을 붙인다. 후기를 지우면 사진도 지워진다")
		void coordinateReport() {
			long reportId = postCoordinateReport(member);

			MvcTestResult upload = uploadTo(member, reportId, photo(null));
			assertThat(upload).hasStatusOk();
			long mediaId = mediaIdOf(upload);
			mediaStorage.put(FakeMediaStorage.keyOf(read(upload, "$.data.uploadUrl")), 1843200, "image/jpeg");
			mediaStorage.put(FakeMediaStorage.keyOf(read(upload, "$.data.thumbUploadUrl")), 61440, "image/jpeg");
			assertThat(complete(member, mediaId)).hasStatusOk();

			assertThat(mvc.get().uri("/api/v1/reports/" + reportId).exchange()).hasStatusOk().bodyJson()
				.isLenientlyEqualTo("""
					{ "data": { "media": [ { "mediaId": %d, "hidden": false } ] } }
					""".formatted(mediaId));

			assertThat(mvc.delete().uri("/api/v1/reports/" + reportId).header("Authorization", bearer(member))
				.exchange()).hasStatusOk();
			assertThat(mediaRepository.count()).isZero();
		}

		@Test
		@DisplayName("명소 후기도 후기 ID로 붙일 수 있다")
		void spotReport() {
			long reportId = reportIdOf(putReport(member, null));

			assertThat(uploadTo(member, reportId, photo(null))).hasStatusOk();
		}

		@Test
		@DisplayName("남의 후기는 403, 없는 후기는 404다")
		void notMine() {
			long reportId = postCoordinateReport(member);

			assertThat(uploadTo(stranger, reportId, photo(null))).hasStatus(403);
			assertThat(uploadTo(member, 999999, photo(null))).hasStatus(404);
		}

		private long postCoordinateReport(Member who) {
			externalApi.photonReverseReturns("reverse-anbandegi-20261125.json");
			MvcTestResult result = mvc.post().uri("/api/v1/reports").header("Authorization", bearer(who))
				.contentType(MediaType.APPLICATION_JSON)
				.content("{ \"latitude\": 37.6227, \"longitude\": 128.7392, \"nightDate\": \"" + NIGHT
					+ "\", \"outcome\": \"CLEAR\" }")
				.exchange();
			return reportIdOf(result);
		}

		private MvcTestResult uploadTo(Member who, long reportId, String body) {
			return mvc.post().uri("/api/v1/reports/" + reportId + "/media").header("Authorization", bearer(who))
				.contentType(MediaType.APPLICATION_JSON).content(body).exchange();
		}
	}

	@Nested
	@DisplayName("POST /api/v1/media/{mediaId}/complete")
	class Complete {

		@Test
		@DisplayName("두 파일이 올라오기 전에 알리면 400이고, 그대로 두어 다시 알릴 수 있다")
		void notUploadedYet() {
			putReport(member, null);
			MvcTestResult upload = upload(member, photo(null));
			long id = mediaIdOf(upload);
			mediaStorage.put(FakeMediaStorage.keyOf(read(upload, "$.data.uploadUrl")), PHOTO_SIZE, "image/jpeg");

			assertThat(complete(member, id)).hasStatus(400).bodyJson()
				.extractingPath("$.message").isEqualTo("파일이 아직 올라가지 않았어요.");

			mediaStorage.put(FakeMediaStorage.keyOf(read(upload, "$.data.thumbUploadUrl")), THUMB_SIZE, "image/jpeg");
			assertThat(complete(member, id)).hasStatusOk();
			// 두 번 알려도 그대로다
			assertThat(complete(member, id)).hasStatusOk();
		}

		@Test
		@DisplayName("올라간 크기나 형식이 다르면 400이고 줄과 파일을 지운다")
		void mismatch() {
			putReport(member, null);
			MvcTestResult upload = upload(member, photo(null));
			long id = mediaIdOf(upload);
			String main = FakeMediaStorage.keyOf(read(upload, "$.data.uploadUrl"));
			String thumb = FakeMediaStorage.keyOf(read(upload, "$.data.thumbUploadUrl"));
			mediaStorage.put(main, PHOTO_SIZE + 1, "image/jpeg");
			mediaStorage.put(thumb, THUMB_SIZE, "image/jpeg");

			assertThat(complete(member, id)).hasStatus(400).bodyJson()
				.extractingPath("$.message").isEqualTo("올린 파일의 크기나 형식이 맞지 않아요. 다시 올려 주세요.");
			assertThat(mediaRepository.findById(id)).isEmpty();
			assertThat(mediaStorage.contains(main)).isFalse();
			assertThat(mediaStorage.contains(thumb)).isFalse();
		}

		@Test
		@DisplayName("남이 올린 것은 403이다")
		void foreign() {
			putReport(member, null);
			long id = mediaIdOf(upload(member, photo(null)));

			assertThat(complete(stranger, id)).hasStatus(403);
		}
	}

	@Nested
	@DisplayName("장소 화면의 후기")
	class Listing {

		@Test
		@DisplayName("붙은 사진을 촬영 정보, 그때의 장비, 글과 함께 준다. 묶음을 고치거나 지워도 사진의 장비는 그대로다")
		void listsMediaWithGearAndText() {
			long gear = createGear(member,
				"{ \"name\": \"A7M4 + 14mm\", \"body\": \"Sony A7M4\", \"lens\": \"14mm f/1.8\", \"extras\": \"삼각대\" }");
			long reportId = reportIdOf(putReport(member, "주차장 왼쪽 끝이 가장 어두웠어요"));
			long id = uploadAndComplete(member, photo(gear));
			mvc.put().uri("/api/v1/members/me/gear-sets/" + gear).header("Authorization", bearer(member))
				.contentType(MediaType.APPLICATION_JSON).content("{ \"name\": \"바꾼 이름\" }").exchange();
			mvc.delete().uri("/api/v1/members/me/gear-sets/" + gear).header("Authorization", bearer(member)).exchange();
			String key = mediaRepository.findById(id).orElseThrow().getObjectKey().replace(".jpg", "");

			assertThat(list(null)).hasStatusOk().bodyJson().isStrictlyEqualTo("""
				{
				  "success": true,
				  "status": 200,
				  "message": "요청이 성공적으로 처리되었습니다.",
				  "data": {
				    "spotId": 1,
				    "total": 1,
				    "counts": { "CLEAR": 1, "PARTLY": 0, "CLOUDED": 0, "NO_ACCESS": 0 },
				    "recent": [
				      {
				        "reportId": %d,
				        "nightDate": "2026-11-27",
				        "createdAt": "2026-11-28T12:00:00Z",
				        "spotId": 1,
				        "spotName": "강릉 안반데기",
				        "memberId": %d,
				        "nickname": "별지기",
				        "moon": "CRESCENT",
				        "outcome": "CLEAR",
				        "conditions": [],
				        "text": "주차장 왼쪽 끝이 가장 어두웠어요",
				        "media": [
				          {
				            "mediaId": %d,
				            "kind": "PHOTO",
				            "url": "https://img.test/%s.jpg",
				            "thumbUrl": "https://img.test/%s-s.jpg",
				            "contentType": "image/jpeg",
				            "width": 2048,
				            "height": 1365,
				            "durationSeconds": null,
				            "shot": {
				              "camera": "SONY ILCE-7M4",
				              "lens": "FE 14mm F1.8 GM",
				              "iso": 3200,
				              "exposureSeconds": 15.0,
				              "fNumber": 1.8,
				              "focalLengthMm": 14.0
				            },
				            "gear": { "name": "A7M4 + 14mm", "body": "Sony A7M4", "lens": "14mm f/1.8", "extras": "삼각대" },
				            "hidden": false
				          }
				        ]
				      }
				    ],
				    "mine": []
				  }
				}
				""".formatted(reportId, member.getId(), id, key, key));
		}

		@Test
		@DisplayName("완료되지 않은 것은 보이지 않고, 사진이 없는 후기의 글은 남에게 보이지 않는다")
		void pendingAndTextWithoutMedia() {
			putReport(member, "사진은 아직이에요");
			upload(member, photo(null));

			assertThat(list(null)).hasStatusOk().bodyJson().isLenientlyEqualTo("""
				{ "data": { "recent": [ { "text": null, "media": [] } ] } }
				""");
			assertThat(list(member)).hasStatusOk().bodyJson().isLenientlyEqualTo("""
				{ "data": { "mine": [ { "text": "사진은 아직이에요", "media": [] } ] } }
				""");
		}

		@Test
		@DisplayName("후기를 다시 남겨도 붙은 사진은 그대로이고, 글을 빼면 글이 없어진다")
		void rewriteKeepsMedia() {
			putReport(member, "처음 글");
			long id = uploadAndComplete(member, photo(null));

			MvcTestResult rewritten = putReport(member, null);

			assertThat(rewritten).hasStatusOk().bodyJson().isLenientlyEqualTo("""
				{ "data": { "text": null, "media": [ { "mediaId": %d } ] } }
				""".formatted(id));
		}

		@Test
		@DisplayName("글은 2000자까지다")
		void textLength() {
			assertThat(putReportRaw(member, NIGHT, "가".repeat(2001))).hasStatus(400);
			assertThat(putReportRaw(member, NIGHT, "가".repeat(2000))).hasStatusOk();
		}
	}

	@Nested
	@DisplayName("지우기")
	class Delete {

		@Test
		@DisplayName("내 사진을 지우면 줄과 두 파일을 지운다. 남의 것은 403이다")
		void deletesOwn() {
			putReport(member, null);
			long id = uploadAndComplete(member, photo(null));
			ReportMedia media = mediaRepository.findById(id).orElseThrow();

			assertThat(mvc.delete().uri("/api/v1/media/" + id).header("Authorization", bearer(stranger)).exchange())
				.hasStatus(403);
			assertThat(mvc.delete().uri("/api/v1/media/" + id).header("Authorization", bearer(member)).exchange())
				.hasStatusOk();

			assertThat(mediaRepository.findById(id)).isEmpty();
			assertThat(mediaStorage.deletedKeys()).contains(media.getObjectKey(), media.getThumbKey());
		}

		@Test
		@DisplayName("후기를 지우면 붙은 사진과 그 신고도 지운다")
		void deletingReportDeletesMedia() {
			putReport(member, null);
			long id = uploadAndComplete(member, photo(null));
			flag(stranger, id, "AD");
			ReportMedia media = mediaRepository.findById(id).orElseThrow();

			assertThat(mvc.delete().uri("/api/v1/spots/1/reports/" + NIGHT).header("Authorization", bearer(member))
				.exchange()).hasStatusOk();

			assertThat(mediaRepository.count()).isZero();
			assertThat(flagRepository.count()).isZero();
			assertThat(mediaStorage.deletedKeys()).contains(media.getObjectKey(), media.getThumbKey());
		}

		@Test
		@DisplayName("탈퇴하면 올린 사진, 장비 묶음, 한 신고를 모두 지운다")
		void withdrawal() {
			putReport(member, null);
			long mine = uploadAndComplete(member, photo(createGear(member, "{ \"name\": \"폰\" }")));
			putReport(stranger, null);
			long theirs = uploadAndComplete(stranger, photo(null));
			flag(member, theirs, "AD");
			flag(stranger, mine, "AD");

			assertThat(mvc.delete().uri("/api/v1/members/me").header("Authorization", bearer(member))
				.contentType(MediaType.APPLICATION_JSON).content("{ \"password\": \"" + PASSWORD + "\" }")
				.exchange()).hasStatusOk();

			assertThat(mediaRepository.findAll()).extracting(ReportMedia::getId).containsExactly(theirs);
			assertThat(flagRepository.count()).isZero();
			assertThat(gearSetRepository.count()).isZero();
		}

		@Test
		@DisplayName("하루 넘게 완료되지 않은 업로드는 정리 작업이 파일과 함께 지운다. 하루가 안 된 것과 완료된 것은 둔다")
		void cleansUpStalePending() {
			putReport(member, null);
			long stale = mediaIdOf(upload(member, photo(null)));
			long done = uploadAndComplete(member, photo(null));
			ReportMedia staleMedia = mediaRepository.findById(stale).orElseThrow();
			clock.setTo(clock.instant().plus(Duration.ofHours(23)));
			long fresh = mediaIdOf(upload(member, photo(null)));
			clock.setTo(clock.instant().plus(Duration.ofHours(1).plusSeconds(1)));

			assertThat(mediaApplicationService.cleanupStalePending()).isEqualTo(1);

			assertThat(mediaRepository.findAll()).extracting(ReportMedia::getId).containsExactlyInAnyOrder(done, fresh);
			assertThat(mediaStorage.deletedKeys()).contains(staleMedia.getObjectKey(), staleMedia.getThumbKey());
		}
	}

	@Nested
	@DisplayName("지운 뒤 남은 업로드 주소")
	class OrphanUploads {

		@Test
		@DisplayName("지운 사진의 주소로 나중에 올린 파일은 주소가 끝난 뒤 정리 작업이 지운다. 남은 사진의 파일은 둔다")
		void sweepsFilesUploadedAfterDelete() {
			putReport(member, null);
			MvcTestResult deletedUpload = upload(member, photo(null));
			long deleted = mediaIdOf(deletedUpload);
			long kept = uploadAndComplete(member, photo(null));
			ReportMedia keptMedia = mediaRepository.findById(kept).orElseThrow();
			assertThat(mvc.delete().uri("/api/v1/media/" + deleted).header("Authorization", bearer(member))
				.exchange()).hasStatusOk();
			// 지운 뒤 아직 살아 있는 주소로 올린다
			String orphan = FakeMediaStorage.keyOf(read(deletedUpload, "$.data.uploadUrl"));
			String orphanThumb = FakeMediaStorage.keyOf(read(deletedUpload, "$.data.thumbUploadUrl"));
			mediaStorage.put(orphan, PHOTO_SIZE, "image/jpeg");
			mediaStorage.put(orphanThumb, THUMB_SIZE, "image/jpeg");

			// 주소가 끝나기 전에는 건드리지 않는다
			clock.setTo(clock.instant().plus(Duration.ofMinutes(14)));
			assertThat(mediaApplicationService.sweepExpiredGrants()).isZero();
			assertThat(mediaStorage.contains(orphan)).isTrue();

			clock.setTo(clock.instant().plus(Duration.ofMinutes(2)));
			assertThat(mediaApplicationService.sweepExpiredGrants()).isEqualTo(1);
			assertThat(mediaStorage.contains(orphan)).isFalse();
			assertThat(mediaStorage.contains(orphanThumb)).isFalse();
			assertThat(mediaStorage.contains(keptMedia.getObjectKey())).isTrue();
			assertThat(mediaStorage.contains(keptMedia.getThumbKey())).isTrue();
			// 한 번 확인한 기록은 다시 보지 않는다
			assertThat(mediaApplicationService.sweepExpiredGrants()).isZero();
			assertThat(grantRepository.findAll()).allMatch(MediaUploadGrant::isSwept);
		}

		@Test
		@DisplayName("하루가 지난 기록은 지운다")
		void dropsGrantsAfterADay() {
			putReport(member, null);
			upload(member, photo(null));
			clock.setTo(clock.instant().plus(Duration.ofHours(23)));
			upload(member, photo(null));
			clock.setTo(clock.instant().plus(Duration.ofHours(1).plusSeconds(1)));

			mediaApplicationService.sweepExpiredGrants();

			assertThat(grantRepository.count()).isEqualTo(1);
		}
	}

	@Nested
	@DisplayName("신고와 관리")
	class Flags {

		private Member admin;

		@BeforeEach
		void setUpAdmin() {
			admin = memberRepository.save(Member.builder()
				.email("photo-admin@example.com").password("password").nickname("운영자").role(Role.ADMIN).build());
		}

		@Test
		@DisplayName("내 사진은 신고할 수 없고, 같은 사람이 두 번 신고하면 409다. 사유가 없으면 400이다")
		void rules() {
			putReport(member, null);
			long id = uploadAndComplete(member, photo(null));

			assertThat(flag(member, id, "AD")).hasStatus(400).bodyJson()
				.extractingPath("$.message").isEqualTo("내가 올린 사진은 신고할 수 없어요.");
			assertThat(flag(stranger, id, "AD")).hasStatusOk();
			assertThat(flag(stranger, id, "ABUSE")).hasStatus(409);
			assertThat(mvc.post().uri("/api/v1/media/" + id + "/flags").header("Authorization", bearer(admin))
				.contentType(MediaType.APPLICATION_JSON).content("{}").exchange()).hasStatus(400);
		}

		@Test
		@DisplayName("사유지나 개인 위치로도 신고한다")
		void privateLocation() {
			putReport(member, null);
			long id = uploadAndComplete(member, photo(null));

			assertThat(flag(stranger, id, "PRIVATE_LOCATION")).hasStatusOk();
			assertThat(flagRepository.count()).isEqualTo(1);
		}

		@Test
		@DisplayName("위치를 공개한 좌표 후기의 사진이 가려지면 그 후기의 좌표도 남에게서 거두고, 관리자가 되살리면 돌아온다")
		void withholdsLocation() {
			externalApi.photonReverseReturns("reverse-anbandegi-20261125.json");
			long reportId = reportIdOf(mvc.post().uri("/api/v1/reports").header("Authorization", bearer(member))
				.contentType(MediaType.APPLICATION_JSON)
				.content("{ \"latitude\": 37.6227, \"longitude\": 128.7392, \"nightDate\": \"" + NIGHT
					+ "\", \"outcome\": \"CLEAR\", \"locationPublic\": true }")
				.exchange());
			MvcTestResult upload = mvc.post().uri("/api/v1/reports/" + reportId + "/media")
				.header("Authorization", bearer(member)).contentType(MediaType.APPLICATION_JSON).content(photo(null))
				.exchange();
			long id = mediaIdOf(upload);
			mediaStorage.put(FakeMediaStorage.keyOf(read(upload, "$.data.uploadUrl")), PHOTO_SIZE, "image/jpeg");
			mediaStorage.put(FakeMediaStorage.keyOf(read(upload, "$.data.thumbUploadUrl")), THUMB_SIZE, "image/jpeg");
			assertThat(complete(member, id)).hasStatusOk();
			Member third = memberRepository.save(Member.local("photo-third@example.com", "password", "셋째"));

			flag(stranger, id, "PRIVATE_LOCATION");
			flag(admin, id, "PRIVATE_LOCATION");
			flag(third, id, "PRIVATE_LOCATION");

			assertThat(mvc.get().uri("/api/v1/reports/" + reportId).exchange()).hasStatusOk().bodyJson()
				.isLenientlyEqualTo("""
					{ "data": { "locationPublic": false, "latitude": null, "longitude": null, "media": [] } }
					""");
			assertThat(mvc.get().uri("/api/v1/reports/" + reportId).header("Authorization", bearer(member))
				.exchange()).bodyJson().isLenientlyEqualTo("""
					{ "data": { "locationPublic": false, "latitude": 37.6227, "longitude": 128.7392 } }
					""");
			assertThat(mvc.get().uri("/api/v1/reports/map").exchange()).hasStatusOk().bodyJson()
				.isLenientlyEqualTo("""
					{ "data": { "points": [], "areas": [ { "latitude": 37.63, "longitude": 128.73, "count": 1 } ] } }
					""");

			assertThat(mvc.post().uri("/api/v1/admin/media/" + id + "/restore").header("Authorization", bearer(admin))
				.exchange()).hasStatusOk();

			assertThat(mvc.get().uri("/api/v1/reports/" + reportId).exchange()).bodyJson().isLenientlyEqualTo("""
				{ "data": { "locationPublic": true, "latitude": 37.6227, "longitude": 128.7392 } }
				""");
			// 이 자리는 안반데기의 피덕령 주차장에서 약 270m라, 위치가 다시 보이면 지도에서는 안반데기의 후기로 센다
			// (docs/decisions.md 2026-12-03 "명소 바로 옆의 좌표 후기")
			assertThat(mvc.get().uri("/api/v1/reports/map").exchange()).bodyJson().isLenientlyEqualTo("""
				{ "data": { "points": [ { "spotId": 1, "latitude": 37.62633, "count": 1 } ], "areas": [] } }
				""");
		}

		@Test
		@DisplayName("세 건이 쌓이면 가린다. 남에게는 사진과 그 후기의 글이 보이지 않고, 내 후기에는 hidden으로 온다")
		void hidesAfterThreeFlags() {
			putReport(member, "글도 함께 가려진다");
			long id = uploadAndComplete(member, photo(null));
			long other = uploadAndComplete(member, photo(null));
			Member third = memberRepository.save(Member.local("photo-third@example.com", "password", "셋째"));

			flag(stranger, id, "AD");
			flag(admin, id, "OFFENSIVE");
			assertThat(list(null)).bodyJson().extractingPath("$.data.recent[0].media").asArray().hasSize(2);
			flag(third, id, "AD");

			assertThat(list(null)).hasStatusOk().bodyJson().isLenientlyEqualTo("""
				{ "data": { "recent": [ { "text": null, "media": [ { "mediaId": %d } ] } ] } }
				""".formatted(other));
			assertThat(list(member)).hasStatusOk().bodyJson().isLenientlyEqualTo("""
				{ "data": { "mine": [ { "text": "글도 함께 가려진다",
				  "media": [ { "mediaId": %d, "hidden": true }, { "mediaId": %d, "hidden": false } ] } ] } }
				""".formatted(id, other));
			// 가려진 것은 더 신고할 수 없다
			assertThat(flag(memberRepository.save(Member.local("photo-fourth@example.com", "p", "넷째")), id, "AD"))
				.hasStatus(404);
		}

		@Test
		@DisplayName("관리자는 가려진 사진을 사유별 신고 수와 함께 보고, 되살리면 신고가 비워지고 다시 보인다")
		void adminReviewsAndRestores() {
			long reportId = reportIdOf(putReport(member, "광고 아님"));
			long id = uploadAndComplete(member, photo(null));
			Member third = memberRepository.save(Member.local("photo-third@example.com", "password", "셋째"));
			flag(stranger, id, "AD");
			flag(admin, id, "AD");
			flag(third, id, "UNRELATED");

			assertThat(mvc.get().uri("/api/v1/admin/media/hidden").header("Authorization", bearer(member)).exchange())
				.hasStatus(403);
			assertThat(mvc.get().uri("/api/v1/admin/media/hidden").header("Authorization", bearer(admin)).exchange())
				.hasStatusOk().bodyJson().isLenientlyEqualTo("""
					{ "data": [ {
					  "media": { "mediaId": %d, "hidden": true },
					  "reportId": %d, "spotId": 1, "nightDate": "2026-11-27", "memberId": %d, "nickname": "별지기",
					  "text": "광고 아님", "flags": { "AD": 2, "UNRELATED": 1 }
					} ] }
					""".formatted(id, reportId, member.getId()));

			assertThat(mvc.post().uri("/api/v1/admin/media/" + id + "/restore").header("Authorization", bearer(admin))
				.exchange()).hasStatusOk();

			assertThat(list(null)).bodyJson().isLenientlyEqualTo("""
				{ "data": { "recent": [ { "text": "광고 아님", "media": [ { "mediaId": %d, "hidden": false } ] } ] } }
				""".formatted(id));
			assertThat(flagRepository.count()).isZero();
			// 되살린 뒤에는 같은 사람이 다시 신고할 수 있다
			assertThat(flag(stranger, id, "AD")).hasStatusOk();
		}

		@Test
		@DisplayName("관리자가 지우면 줄과 파일이 지워진다. 관리자가 아니면 403이다")
		void adminDeletes() {
			putReport(member, null);
			long id = uploadAndComplete(member, photo(null));

			assertThat(mvc.delete().uri("/api/v1/admin/media/" + id).header("Authorization", bearer(stranger))
				.exchange()).hasStatus(403);
			assertThat(mvc.delete().uri("/api/v1/admin/media/" + id).header("Authorization", bearer(admin))
				.exchange()).hasStatusOk();
			assertThat(mediaRepository.findById(id)).isEmpty();
		}
	}

	private String photo(Long gearSetId) {
		return """
			{
			  "kind": "PHOTO", "contentType": "image/jpeg", "size": 1843200, "thumbSize": 61440,
			  "width": 2048, "height": 1365,
			  "shot": { "camera": "SONY ILCE-7M4", "lens": "FE 14mm F1.8 GM", "iso": 3200,
			            "exposureSeconds": 15, "fNumber": 1.8, "focalLengthMm": 14 }%s
			}
			""".formatted(gearSetId == null ? "" : ", \"gearSetId\": " + gearSetId);
	}

	private static String video(String contentType, double seconds) {
		return """
			{ "kind": "VIDEO", "contentType": "%s", "size": 20000000, "thumbSize": 50000,
			  "width": 1920, "height": 1080, "durationSeconds": %s }
			""".formatted(contentType, seconds);
	}

	private MvcTestResult putReport(Member who, String text) {
		return putReport(who, NIGHT, text);
	}

	private MvcTestResult putReport(Member who, String night, String text) {
		MvcTestResult result = putReportRaw(who, night, text);
		assertThat(result).hasStatusOk();
		return result;
	}

	private MvcTestResult putReportRaw(Member who, String night, String text) {
		String body = (text == null) ? "{ \"outcome\": \"CLEAR\" }"
			: "{ \"outcome\": \"CLEAR\", \"text\": \"" + text + "\" }";
		return mvc.put().uri("/api/v1/spots/" + ANBANDEGI + "/reports/" + night)
			.header("Authorization", bearer(who)).contentType(MediaType.APPLICATION_JSON).content(body).exchange();
	}

	private MvcTestResult upload(Member who, String body) {
		return upload(who, NIGHT, body);
	}

	private MvcTestResult upload(Member who, String night, String body) {
		return mvc.post().uri("/api/v1/spots/" + ANBANDEGI + "/reports/" + night + "/media")
			.header("Authorization", bearer(who)).contentType(MediaType.APPLICATION_JSON).content(body).exchange();
	}

	/** 업로드 주소를 받아 두 파일을 올린 것처럼 두고 완료를 알린다 */
	private long uploadAndComplete(Member who, String body) {
		MvcTestResult upload = upload(who, body);
		long size = ((Number) JsonPath.read(body, "$.size")).longValue();
		long thumbSize = ((Number) JsonPath.read(body, "$.thumbSize")).longValue();
		String type = JsonPath.read(body, "$.contentType");
		mediaStorage.put(FakeMediaStorage.keyOf(read(upload, "$.data.uploadUrl")), size, type);
		mediaStorage.put(FakeMediaStorage.keyOf(read(upload, "$.data.thumbUploadUrl")), thumbSize, "image/jpeg");
		long id = mediaIdOf(upload);
		assertThat(complete(who, id)).hasStatusOk();
		return id;
	}

	private MvcTestResult complete(Member who, long mediaId) {
		return mvc.post().uri("/api/v1/media/" + mediaId + "/complete").header("Authorization", bearer(who)).exchange();
	}

	private MvcTestResult flag(Member who, long mediaId, String reason) {
		return mvc.post().uri("/api/v1/media/" + mediaId + "/flags").header("Authorization", bearer(who))
			.contentType(MediaType.APPLICATION_JSON).content("{ \"reason\": \"" + reason + "\" }").exchange();
	}

	private MvcTestResult list(Member who) {
		var request = mvc.get().uri("/api/v1/spots/" + ANBANDEGI + "/reports");
		if (who != null) {
			request = request.header("Authorization", bearer(who));
		}
		return request.exchange();
	}

	private long createGear(Member who, String body) {
		MvcTestResult result = mvc.post().uri("/api/v1/members/me/gear-sets").header("Authorization", bearer(who))
			.contentType(MediaType.APPLICATION_JSON).content(body).exchange();
		return ((Number) JsonPath.read(bodyOf(result), "$.data.gearSetId")).longValue();
	}

	/** 그 시각에 업로드 주소를 받은 것처럼 기록만 둔다. 사진 줄은 지웠다고 친다 */
	private void saveGrants(Member who, MediaKind kind, int count, Instant issuedAt) {
		for (int i = 0; i < count; i++) {
			grantRepository.save(new MediaUploadGrant(who.getId(), kind, "k" + i, "t" + i, issuedAt,
				issuedAt.plus(Duration.ofMinutes(15))));
		}
	}

	private long reportIdOf(MvcTestResult result) {
		return ((Number) JsonPath.read(bodyOf(result), "$.data.reportId")).longValue();
	}

	private long mediaIdOf(MvcTestResult result) {
		return ((Number) JsonPath.read(bodyOf(result), "$.data.mediaId")).longValue();
	}

	private String read(MvcTestResult result, String path) {
		return JsonPath.read(bodyOf(result), path);
	}

	private String bearer(Member who) {
		return "Bearer " + jwtTokenProvider.createAccessToken(who.getId());
	}

	private static String bodyOf(MvcTestResult result) {
		assertThat(result).hasStatusOk();
		try {
			return result.getResponse().getContentAsString(StandardCharsets.UTF_8);
		} catch (java.io.UnsupportedEncodingException e) {
			throw new IllegalStateException(e);
		}
	}
}
