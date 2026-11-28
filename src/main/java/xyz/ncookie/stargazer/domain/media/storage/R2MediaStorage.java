package xyz.ncookie.stargazer.domain.media.storage;

import java.time.Clock;
import java.time.Duration;
import java.util.Optional;

import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.HeadObjectRequest;
import software.amazon.awssdk.services.s3.model.HeadObjectResponse;
import software.amazon.awssdk.services.s3.model.NoSuchKeyException;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.model.S3Exception;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.presigner.model.PresignedPutObjectRequest;

/**
 * Cloudflare R2. S3 호환 API를 쓰고, R2는 리전을 "auto"로, 버킷을 경로로 부른다.
 * https://developers.cloudflare.com/r2/api/s3/api/
 */
public class R2MediaStorage implements MediaStorage {

	private final S3Client s3;
	private final S3Presigner presigner;
	private final String bucket;
	private final String publicBaseUrl;
	private final Clock clock;

	public R2MediaStorage(S3Client s3, S3Presigner presigner, String bucket, String publicBaseUrl, Clock clock) {
		this.s3 = s3;
		this.presigner = presigner;
		this.bucket = bucket;
		this.publicBaseUrl = publicBaseUrl.endsWith("/")
			? publicBaseUrl.substring(0, publicBaseUrl.length() - 1) : publicBaseUrl;
		this.clock = clock;
	}

	@Override
	public boolean enabled() {
		return true;
	}

	@Override
	public PresignedUpload presignPut(String key, String contentType, long contentLength, Duration ttl) {
		PresignedPutObjectRequest presigned = presigner.presignPutObject(builder -> builder
			.signatureDuration(ttl)
			.putObjectRequest(PutObjectRequest.builder()
				.bucket(bucket)
				.key(key)
				.contentType(contentType)
				.contentLength(contentLength)
				.build()));
		return new PresignedUpload(presigned.url().toString(), clock.instant().plus(ttl));
	}

	@Override
	public Optional<StoredObject> head(String key) {
		try {
			HeadObjectResponse head = s3.headObject(HeadObjectRequest.builder().bucket(bucket).key(key).build());
			return Optional.of(new StoredObject(head.contentLength(), head.contentType()));
		} catch (NoSuchKeyException missing) {
			return Optional.empty();
		} catch (S3Exception e) {
			// HEAD의 404는 본문이 없어 NoSuchKeyException이 아니라 상태 코드만 실린 S3Exception으로 올 때가 있다
			if (e.statusCode() == 404) {
				return Optional.empty();
			}
			throw e;
		}
	}

	@Override
	public void delete(String key) {
		s3.deleteObject(DeleteObjectRequest.builder().bucket(bucket).key(key).build());
	}

	@Override
	public String publicUrl(String key) {
		return publicBaseUrl + "/" + key;
	}
}
