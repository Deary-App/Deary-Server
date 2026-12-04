package com.deary.server.global.storage;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "storage.supabase")
public record StorageProperties(
		String url,
		String serviceRoleKey,
		String profileBucket,
		String diaryBucket,
		Duration downloadUrlExpiration,
		Duration downloadUrlReuse
) {

	public StorageProperties {
		// 재사용 중인 URL이 만료되지 않도록 재사용 기간은 유효시간보다 짧아야 한다.
		if (downloadUrlReuse.compareTo(downloadUrlExpiration) >= 0) {
			throw new IllegalArgumentException("storage.supabase.download-url-reuse는 download-url-expiration보다 짧아야 합니다.");
		}
	}

	public boolean configured() {
		return url != null && !url.isBlank() && serviceRoleKey != null && !serviceRoleKey.isBlank();
	}

}
