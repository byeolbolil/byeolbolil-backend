package xyz.ncookie.stargazer.global.config;

import java.net.URI;
import java.time.Clock;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import lombok.extern.slf4j.Slf4j;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.http.urlconnection.UrlConnectionHttpClient;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.S3Configuration;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import xyz.ncookie.stargazer.domain.media.storage.DisabledMediaStorage;
import xyz.ncookie.stargazer.domain.media.storage.MediaStorage;
import xyz.ncookie.stargazer.domain.media.storage.R2MediaStorage;

/**
 * 사진 저장소. R2 엔드포인트나 키가 비어 있으면 업로드를 끈 저장소를 쓴다(로컬 개발).
 */
@Slf4j
@Configuration
public class MediaStorageConfig {

	@Bean
	MediaStorage mediaStorage(
		@Value("${media.r2.endpoint:}") String endpoint,
		@Value("${media.r2.bucket:}") String bucket,
		@Value("${media.r2.access-key-id:}") String accessKeyId,
		@Value("${media.r2.secret-access-key:}") String secretAccessKey,
		@Value("${media.public-base-url:}") String publicBaseUrl,
		Clock clock
	) {
		if (endpoint.isBlank() || bucket.isBlank() || accessKeyId.isBlank() || secretAccessKey.isBlank()
			|| publicBaseUrl.isBlank()) {
			log.warn("R2 설정이 비어 있어 사진과 영상 올리기를 끈다");
			return new DisabledMediaStorage(publicBaseUrl);
		}
		return new R2MediaStorage(
			r2Client(endpoint, accessKeyId, secretAccessKey),
			r2Presigner(endpoint, accessKeyId, secretAccessKey),
			bucket, publicBaseUrl, clock);
	}

	// R2는 리전을 "auto"로 받는다. 버킷은 경로로 부른다(path-style)
	private static final Region R2_REGION = Region.of("auto");

	private static S3Configuration pathStyle() {
		return S3Configuration.builder().pathStyleAccessEnabled(true).build();
	}

	static S3Client r2Client(String endpoint, String accessKeyId, String secretAccessKey) {
		return S3Client.builder()
			.endpointOverride(URI.create(endpoint))
			.region(R2_REGION)
			.credentialsProvider(StaticCredentialsProvider.create(AwsBasicCredentials.create(accessKeyId, secretAccessKey)))
			.serviceConfiguration(pathStyle())
			.httpClient(UrlConnectionHttpClient.create())
			.build();
	}

	static S3Presigner r2Presigner(String endpoint, String accessKeyId, String secretAccessKey) {
		return S3Presigner.builder()
			.endpointOverride(URI.create(endpoint))
			.region(R2_REGION)
			.credentialsProvider(StaticCredentialsProvider.create(AwsBasicCredentials.create(accessKeyId, secretAccessKey)))
			.serviceConfiguration(pathStyle())
			.build();
	}
}
