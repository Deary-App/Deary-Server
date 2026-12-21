package com.deary.server.global.storage;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.util.unit.DataSize;

/**
 * S3 호환 오브젝트 스토리지(onpod bucket) 설정.
 */
@ConfigurationProperties(prefix = "storage.s3")
public record StorageProperties(
		String endpoint,
		String region,
		String accessKeyId,
		String secretAccessKey,
		String profileBucket,
		String profilePublicUrl,
		String diaryBucket,
		Duration uploadUrlExpiration,
		Duration downloadUrlExpiration,
		Duration downloadUrlReuse,
		DataSize maxImageSize
) {

	// S3 서명 URL은 최대 7일까지만 유효하다.
	private static final Duration MAX_PRESIGN_EXPIRATION = Duration.ofDays(7);

	public StorageProperties {
		// 재사용 중인 URL이 만료되지 않도록 재사용 기간은 유효시간보다 짧아야 한다.
		if (downloadUrlReuse.compareTo(downloadUrlExpiration) >= 0) {
			throw new IllegalArgumentException("storage.s3.download-url-reuse는 download-url-expiration보다 짧아야 합니다.");
		}
		if (downloadUrlExpiration.compareTo(MAX_PRESIGN_EXPIRATION) > 0
				|| uploadUrlExpiration.compareTo(MAX_PRESIGN_EXPIRATION) > 0) {
			throw new IllegalArgumentException("storage.s3 서명 URL 유효시간은 7일을 넘을 수 없습니다.");
		}
		// 키만 있고 공개 주소가 비면 프로필 사진 주소가 null이 되어 사진과 자동 검수 대상이 조용히 빠진다.
		if (hasText(endpoint) && hasText(accessKeyId) && hasText(secretAccessKey) && !hasText(profilePublicUrl)) {
			throw new IllegalArgumentException("storage.s3.profile-public-url이 비어 있습니다.");
		}
	}

	public boolean configured() {
		return hasText(endpoint) && hasText(accessKeyId) && hasText(secretAccessKey);
	}

	private static boolean hasText(String value) {
		return value != null && !value.isBlank();
	}

}
