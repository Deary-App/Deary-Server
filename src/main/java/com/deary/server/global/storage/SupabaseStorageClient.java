package com.deary.server.global.storage;

import com.deary.server.global.exception.CustomException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

@Slf4j
@Component
@EnableConfigurationProperties(StorageProperties.class)
public class SupabaseStorageClient {

	private static final String STORAGE_PATH = "/storage/v1";
	private static final int LIST_LIMIT = 1000;

	private final StorageProperties properties;
	private final RestClient restClient;
	// 같은 사진에 같은 URL을 돌려줘야 앱 이미지 캐시와 CDN이 재사용할 수 있어 서명 URL을 재사용 기간 동안 보관한다.
	private final Map<String, CachedDownloadUrl> downloadUrlCache = new ConcurrentHashMap<>();

	public SupabaseStorageClient(StorageProperties properties) {
		this.properties = properties;
		this.restClient = RestClient.builder()
				.baseUrl(trimTrailingSlash(properties.url()) + STORAGE_PATH)
				.defaultHeader(HttpHeaders.AUTHORIZATION, "Bearer " + properties.serviceRoleKey())
				.defaultHeader("apikey", properties.serviceRoleKey())
				.build();
	}

	public String createUploadUrl(String bucket, String path) {
		ensureConfigured();
		SignedUploadResponse response = call("upload-url", () -> restClient.post()
				.uri("/object/upload/sign/" + bucket + "/" + path)
				.contentType(MediaType.APPLICATION_JSON)
				.body(Map.of())
				.retrieve()
				.body(SignedUploadResponse.class));
		return absoluteUrl(response.url());
	}

	public String createDownloadUrl(String bucket, String path) {
		ensureConfigured();
		Instant now = Instant.now();
		String cachedUrl = cachedDownloadUrl(bucket, path, now);
		if (cachedUrl != null) {
			return cachedUrl;
		}
		SignedDownloadResponse response = call("download-url", () -> restClient.post()
				.uri("/object/sign/" + bucket + "/" + path)
				.contentType(MediaType.APPLICATION_JSON)
				.body(Map.of("expiresIn", properties.downloadUrlExpiration().toSeconds()))
				.retrieve()
				.body(SignedDownloadResponse.class));
		String url = absoluteUrl(response.signedURL());
		cacheDownloadUrl(bucket, path, url, now);
		return url;
	}

	public Map<String, String> createDownloadUrls(String bucket, List<String> paths) {
		if (paths.isEmpty() || !properties.configured()) {
			return Map.of();
		}
		Instant now = Instant.now();
		Map<String, String> urls = new HashMap<>();
		List<String> unsignedPaths = new ArrayList<>();
		for (String path : paths) {
			String cachedUrl = cachedDownloadUrl(bucket, path, now);
			if (cachedUrl != null) {
				urls.put(path, cachedUrl);
			} else if (!unsignedPaths.contains(path)) {
				unsignedPaths.add(path);
			}
		}
		if (unsignedPaths.isEmpty()) {
			return urls;
		}
		SignedDownloadItem[] items = call("download-urls", () -> restClient.post()
				.uri("/object/sign/" + bucket)
				.contentType(MediaType.APPLICATION_JSON)
				.body(Map.of("expiresIn", properties.downloadUrlExpiration().toSeconds(), "paths", unsignedPaths))
				.retrieve()
				.body(SignedDownloadItem[].class));
		evictExpiredDownloadUrls(now);
		for (SignedDownloadItem item : items) {
			if (item.path() != null && item.signedURL() != null) {
				String url = absoluteUrl(item.signedURL());
				urls.put(item.path(), url);
				cacheDownloadUrl(bucket, item.path(), url, now);
			}
		}
		return urls;
	}

	public void removeFiles(String bucket, List<String> paths) {
		if (paths.isEmpty() || !properties.configured()) {
			return;
		}
		try {
			deleteObjects(bucket, paths);
		} catch (RestClientException exception) {
			log.warn("Storage 파일 삭제 실패: bucket={}, reason={}", bucket, exception.getClass().getSimpleName());
		}
	}

	public String publicUrl(String bucket, String path) {
		if (path == null || !properties.configured()) {
			return null;
		}
		return trimTrailingSlash(properties.url()) + STORAGE_PATH + "/object/public/" + bucket + "/" + path;
	}

	public void removeFolder(String bucket, String folder) {
		if (!properties.configured()) {
			return;
		}
		try {
			StoredObject[] objects = restClient.post()
					.uri("/object/list/" + bucket)
					.contentType(MediaType.APPLICATION_JSON)
					.body(Map.of("prefix", folder, "limit", LIST_LIMIT))
					.retrieve()
					.body(StoredObject[].class);
			if (objects == null || objects.length == 0) {
				return;
			}
			List<String> paths = Arrays.stream(objects).map(object -> folder + object.name()).toList();
			deleteObjects(bucket, paths);
		} catch (RestClientException exception) {
			log.warn("Storage 파일 삭제 실패: bucket={}, reason={}", bucket, exception.getClass().getSimpleName());
		}
	}

	private void deleteObjects(String bucket, List<String> paths) {
		restClient.method(HttpMethod.DELETE)
				.uri("/object/" + bucket)
				.contentType(MediaType.APPLICATION_JSON)
				.body(Map.of("prefixes", paths))
				.retrieve()
				.toBodilessEntity();
	}

	private <T> T call(String action, Supplier<T> request) {
		try {
			T response = request.get();
			if (response == null) {
				throw new CustomException(StorageErrorCode.STORAGE_UNAVAILABLE);
			}
			return response;
		} catch (RestClientException exception) {
			log.warn("Storage 요청 실패: action={}, reason={}", action, exception.getClass().getSimpleName());
			throw new CustomException(StorageErrorCode.STORAGE_UNAVAILABLE);
		}
	}

	private String cachedDownloadUrl(String bucket, String path, Instant now) {
		CachedDownloadUrl cached = downloadUrlCache.get(cacheKey(bucket, path));
		if (cached == null || !cached.reusableAt(now)) {
			return null;
		}
		return cached.url();
	}

	private void cacheDownloadUrl(String bucket, String path, String url, Instant issuedAt) {
		downloadUrlCache.put(cacheKey(bucket, path), new CachedDownloadUrl(url, issuedAt.plus(properties.downloadUrlReuse())));
	}

	private void evictExpiredDownloadUrls(Instant now) {
		downloadUrlCache.values().removeIf(cached -> !cached.reusableAt(now));
	}

	private static String cacheKey(String bucket, String path) {
		return bucket + "/" + path;
	}

	private void ensureConfigured() {
		if (!properties.configured()) {
			log.warn("Storage 설정이 비어 있어 요청을 처리할 수 없습니다.");
			throw new CustomException(StorageErrorCode.STORAGE_UNAVAILABLE);
		}
	}

	private String absoluteUrl(String relativeUrl) {
		return trimTrailingSlash(properties.url()) + STORAGE_PATH + relativeUrl;
	}

	private static String trimTrailingSlash(String url) {
		if (url == null) {
			return "";
		}
		return url.endsWith("/") ? url.substring(0, url.length() - 1) : url;
	}

	private record SignedUploadResponse(String url) {
	}

	private record SignedDownloadResponse(String signedURL) {
	}

	private record SignedDownloadItem(String path, String signedURL) {
	}

	private record StoredObject(String name) {
	}

	private record CachedDownloadUrl(String url, Instant reuseUntil) {

		boolean reusableAt(Instant now) {
			return now.isBefore(reuseUntil);
		}

	}

}
