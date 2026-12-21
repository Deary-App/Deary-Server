package com.deary.server.global.storage;

import com.deary.server.global.exception.CustomException;
import java.io.ByteArrayInputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

/**
 * S3 호환 오브젝트 스토리지(onpod bucket) 클라이언트. 앱은 서명 URL로 바로 올리고 내려받고, 서버는 목록·크기 확인·삭제만 한다.
 */
@Slf4j
@Component
@EnableConfigurationProperties(StorageProperties.class)
public class StorageClient {

	// 앱은 사진을 JPEG로 바꿔 올린다. 업로드 URL 서명에 넣어 다른 형식으로는 올릴 수 없게 한다.
	private static final String UPLOAD_CONTENT_TYPE = "image/jpeg";
	// 일기 저장 트랜잭션 안에서도 부르므로 저장소가 응답하지 않을 때 무한히 기다리지 않게 한다.
	private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(3);
	private static final Duration READ_TIMEOUT = Duration.ofSeconds(5);

	private final StorageProperties properties;
	private final S3RequestSigner signer;
	private final RestClient restClient;
	// 같은 사진에 같은 URL을 돌려줘야 앱 이미지 캐시와 CDN이 재사용할 수 있어 서명 URL을 재사용 기간 동안 보관한다.
	private final Map<String, CachedDownloadUrl> downloadUrlCache = new ConcurrentHashMap<>();

	public StorageClient(StorageProperties properties) {
		this.properties = properties;
		JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(
				HttpClient.newBuilder().connectTimeout(CONNECT_TIMEOUT).build());
		requestFactory.setReadTimeout(READ_TIMEOUT);
		this.restClient = RestClient.builder().requestFactory(requestFactory).build();
		this.signer = properties.configured()
				? new S3RequestSigner(properties.endpoint(), properties.region(), properties.accessKeyId(),
						properties.secretAccessKey())
				: null;
	}

	public String createUploadUrl(String bucket, String path) {
		ensureConfigured();
		return signer.presign("PUT", bucket, path, Map.of(HttpHeaders.CONTENT_TYPE, UPLOAD_CONTENT_TYPE),
				properties.uploadUrlExpiration(), Instant.now());
	}

	public String createDownloadUrl(String bucket, String path) {
		ensureConfigured();
		return downloadUrl(bucket, path, Instant.now());
	}

	public Map<String, String> createDownloadUrls(String bucket, List<String> paths) {
		if (paths.isEmpty() || !properties.configured()) {
			return Map.of();
		}
		Instant now = Instant.now();
		evictExpiredDownloadUrls(now);
		Map<String, String> urls = new HashMap<>();
		for (String path : paths) {
			urls.computeIfAbsent(path, key -> downloadUrl(bucket, key, now));
		}
		return urls;
	}

	/**
	 * 프로필 버킷(공개 버킷) 사진의 CDN 주소.
	 */
	public String publicUrl(String path) {
		if (path == null || properties.profilePublicUrl() == null || properties.profilePublicUrl().isBlank()) {
			return null;
		}
		return trimTrailingSlash(properties.profilePublicUrl()) + "/" + path;
	}

	/**
	 * 앱이 업로드 URL로 올린 사진이 실제로 있고 크기 제한 안인지 확인한다. 서명 URL로는 크기를 막을 수 없어 저장할 때 확인한다.
	 */
	public boolean isUploadedImageValid(String bucket, String path) {
		ensureConfigured();
		S3RequestSigner.SignedRequest request = signer.sign("HEAD", bucket, path, Map.of(), Instant.now());
		try {
			ResponseEntity<Void> response = restClient.head()
					.uri(request.uri())
					.headers(headers -> request.headers().forEach(headers::set))
					.retrieve()
					.toBodilessEntity();
			long size = response.getHeaders().getContentLength();
			return size >= 0 && size <= properties.maxImageSize().toBytes();
		} catch (HttpClientErrorException.NotFound exception) {
			return false;
		} catch (RestClientException exception) {
			log.warn("Storage 요청 실패: action=head, reason={}", exception.getClass().getSimpleName());
			throw new CustomException(StorageErrorCode.STORAGE_UNAVAILABLE);
		}
	}

	public void removeFiles(String bucket, List<String> paths) {
		if (paths.isEmpty() || !properties.configured()) {
			return;
		}
		deleteObjects(bucket, paths);
	}

	/**
	 * 폴더(prefix) 안의 파일을 모두 지운다. 목록은 페이지로 나눠 오므로 끝까지 넘겨 가며 모은다.
	 */
	public void removeFolder(String bucket, String folder) {
		if (!properties.configured()) {
			return;
		}
		List<String> paths = new ArrayList<>();
		try {
			String continuationToken = null;
			do {
				ObjectListPage page = listObjects(bucket, folder, continuationToken);
				paths.addAll(page.keys());
				continuationToken = page.nextContinuationToken();
			} while (continuationToken != null);
		} catch (RestClientException | IllegalStateException exception) {
			log.warn("Storage 파일 삭제 실패: bucket={}, reason={}", bucket, exception.getClass().getSimpleName());
		}
		deleteObjects(bucket, paths);
	}

	private ObjectListPage listObjects(String bucket, String prefix, String continuationToken) {
		Map<String, String> query = new HashMap<>();
		query.put("list-type", "2");
		query.put("prefix", prefix);
		if (continuationToken != null) {
			query.put("continuation-token", continuationToken);
		}
		S3RequestSigner.SignedRequest request = signer.sign("GET", bucket, null, query, Instant.now());
		byte[] body = restClient.get()
				.uri(request.uri())
				.headers(headers -> request.headers().forEach(headers::set))
				.retrieve()
				.body(byte[].class);
		return ObjectListPage.parse(body);
	}

	// onpod 게이트웨이는 여러 파일을 한 번에 지우는 DeleteObjects를 지원하지 않아 한 장씩 지운다.
	private void deleteObjects(String bucket, List<String> paths) {
		int failed = 0;
		for (String path : paths) {
			S3RequestSigner.SignedRequest request = signer.sign("DELETE", bucket, path, Map.of(), Instant.now());
			try {
				restClient.method(HttpMethod.DELETE)
						.uri(request.uri())
						.headers(headers -> request.headers().forEach(headers::set))
						.retrieve()
						.toBodilessEntity();
			} catch (RestClientException exception) {
				failed++;
			}
		}
		if (failed > 0) {
			log.warn("Storage 파일 삭제 실패: bucket={}, failed={}/{}", bucket, failed, paths.size());
		}
	}

	private String downloadUrl(String bucket, String path, Instant now) {
		String cacheKey = bucket + "/" + path;
		CachedDownloadUrl cached = downloadUrlCache.get(cacheKey);
		if (cached != null && cached.reusableAt(now)) {
			return cached.url();
		}
		String url = signer.presign("GET", bucket, path, Map.of(), properties.downloadUrlExpiration(), now);
		downloadUrlCache.put(cacheKey, new CachedDownloadUrl(url, now.plus(properties.downloadUrlReuse())));
		return url;
	}

	private void evictExpiredDownloadUrls(Instant now) {
		downloadUrlCache.values().removeIf(cached -> !cached.reusableAt(now));
	}

	private void ensureConfigured() {
		if (!properties.configured()) {
			log.warn("Storage 설정이 비어 있어 요청을 처리할 수 없습니다.");
			throw new CustomException(StorageErrorCode.STORAGE_UNAVAILABLE);
		}
	}

	private static String trimTrailingSlash(String url) {
		return url.endsWith("/") ? url.substring(0, url.length() - 1) : url;
	}

	private record CachedDownloadUrl(String url, Instant reuseUntil) {

		boolean reusableAt(Instant now) {
			return now.isBefore(reuseUntil);
		}

	}

	private record ObjectListPage(List<String> keys, String nextContinuationToken) {

		static ObjectListPage parse(byte[] body) {
			if (body == null) {
				throw new IllegalStateException("빈 목록 응답");
			}
			try {
				DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
				factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
				factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
				factory.setExpandEntityReferences(false);
				Document document = factory.newDocumentBuilder().parse(new ByteArrayInputStream(body));
				Element root = document.getDocumentElement();
				List<String> keys = new ArrayList<>();
				NodeList contents = root.getElementsByTagName("Contents");
				for (int i = 0; i < contents.getLength(); i++) {
					keys.add(text((Element) contents.item(i), "Key"));
				}
				boolean truncated = "true".equalsIgnoreCase(text(root, "IsTruncated"));
				String token = truncated ? text(root, "NextContinuationToken") : null;
				return new ObjectListPage(keys, token == null || token.isBlank() ? null : token);
			} catch (Exception exception) {
				throw new IllegalStateException("목록 응답을 읽을 수 없습니다.", exception);
			}
		}

		private static String text(Element parent, String tagName) {
			NodeList nodes = parent.getElementsByTagName(tagName);
			return nodes.getLength() == 0 ? null : nodes.item(0).getTextContent();
		}

	}

}
