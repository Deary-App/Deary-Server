package com.deary.server.global.storage;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/**
 * S3 Signature Version 4 서명. 서명 URL(쿼리 서명)과 서버 요청용 Authorization 헤더를 만든다.
 * 경로 스타일 주소(endpoint/bucket/key)만 지원한다.
 */
class S3RequestSigner {

	private static final String ALGORITHM = "AWS4-HMAC-SHA256";
	private static final String SERVICE = "s3";
	private static final String UNSIGNED_PAYLOAD = "UNSIGNED-PAYLOAD";
	private static final DateTimeFormatter AMZ_DATE = DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss'Z'")
			.withZone(ZoneOffset.UTC);
	private static final DateTimeFormatter DATE_STAMP = DateTimeFormatter.ofPattern("yyyyMMdd").withZone(ZoneOffset.UTC);

	private final String scheme;
	private final String host;
	private final String basePath;
	private final String region;
	private final String accessKeyId;
	private final String secretAccessKey;

	S3RequestSigner(String endpoint, String region, String accessKeyId, String secretAccessKey) {
		URI uri = URI.create(trimTrailingSlash(endpoint));
		this.scheme = uri.getScheme();
		this.host = uri.getPort() == -1 ? uri.getHost() : uri.getHost() + ":" + uri.getPort();
		this.basePath = uri.getRawPath() == null ? "" : uri.getRawPath();
		this.region = region;
		this.accessKeyId = accessKeyId;
		this.secretAccessKey = secretAccessKey;
	}

	/**
	 * 서명 URL. 앱이 이 URL로 서버를 거치지 않고 바로 올리거나 내려받는다.
	 *
	 * @param headers 요청자가 같은 값으로 보내야 하는 헤더(예: Content-Type). host는 자동으로 들어간다
	 */
	String presign(String method, String bucket, String key, Map<String, String> headers, Duration expiration,
			Instant now) {
		String canonicalUri = canonicalUri(bucket, key);
		Map<String, String> signedHeaders = signedHeaders(headers);
		String signedHeaderNames = String.join(";", signedHeaders.keySet());
		Map<String, String> query = new TreeMap<>();
		query.put("X-Amz-Algorithm", ALGORITHM);
		query.put("X-Amz-Credential", accessKeyId + "/" + scope(now));
		query.put("X-Amz-Date", AMZ_DATE.format(now));
		query.put("X-Amz-Expires", String.valueOf(expiration.toSeconds()));
		query.put("X-Amz-SignedHeaders", signedHeaderNames);
		String canonicalQuery = canonicalQuery(query);
		String canonicalRequest = String.join("\n", method, canonicalUri, canonicalQuery,
				canonicalHeaders(signedHeaders), signedHeaderNames, UNSIGNED_PAYLOAD);
		String signature = sign(canonicalRequest, now);
		return scheme + "://" + host + canonicalUri + "?" + canonicalQuery + "&X-Amz-Signature=" + signature;
	}

	/**
	 * 서버가 직접 보내는 요청(목록, 크기 확인, 삭제). 반환한 URI와 헤더를 그대로 써서 보내야 한다.
	 *
	 * @param key 버킷 자체에 보내는 요청이면 null
	 */
	SignedRequest sign(String method, String bucket, String key, Map<String, String> query, Instant now) {
		String canonicalUri = key == null ? canonicalUri(bucket) : canonicalUri(bucket, key);
		String canonicalQuery = canonicalQuery(new TreeMap<>(query));
		Map<String, String> headers = new TreeMap<>();
		headers.put("host", host);
		headers.put("x-amz-content-sha256", UNSIGNED_PAYLOAD);
		headers.put("x-amz-date", AMZ_DATE.format(now));
		String signedHeaderNames = String.join(";", headers.keySet());
		String canonicalRequest = String.join("\n", method, canonicalUri, canonicalQuery, canonicalHeaders(headers),
				signedHeaderNames, UNSIGNED_PAYLOAD);
		String authorization = ALGORITHM + " Credential=" + accessKeyId + "/" + scope(now)
				+ ", SignedHeaders=" + signedHeaderNames + ", Signature=" + sign(canonicalRequest, now);
		Map<String, String> requestHeaders = new LinkedHashMap<>();
		requestHeaders.put("x-amz-content-sha256", UNSIGNED_PAYLOAD);
		requestHeaders.put("x-amz-date", headers.get("x-amz-date"));
		requestHeaders.put("Authorization", authorization);
		String url = scheme + "://" + host + canonicalUri + (canonicalQuery.isEmpty() ? "" : "?" + canonicalQuery);
		return new SignedRequest(URI.create(url), requestHeaders);
	}

	private Map<String, String> signedHeaders(Map<String, String> headers) {
		Map<String, String> signed = new TreeMap<>();
		signed.put("host", host);
		headers.forEach((name, value) -> signed.put(name.toLowerCase(), value.strip()));
		return signed;
	}

	private String canonicalUri(String bucket) {
		return basePath + "/" + encode(bucket, false);
	}

	private String canonicalUri(String bucket, String key) {
		return canonicalUri(bucket) + "/" + encode(key, true);
	}

	private static String canonicalQuery(Map<String, String> sortedQuery) {
		return sortedQuery.entrySet().stream()
				.map(entry -> encode(entry.getKey(), false) + "=" + encode(entry.getValue(), false))
				.collect(Collectors.joining("&"));
	}

	private static String canonicalHeaders(Map<String, String> sortedHeaders) {
		StringBuilder builder = new StringBuilder();
		sortedHeaders.forEach((name, value) -> builder.append(name).append(':').append(value).append('\n'));
		return builder.toString();
	}

	private String scope(Instant now) {
		return DATE_STAMP.format(now) + "/" + region + "/" + SERVICE + "/aws4_request";
	}

	private String sign(String canonicalRequest, Instant now) {
		String stringToSign = String.join("\n", ALGORITHM, AMZ_DATE.format(now), scope(now), sha256Hex(canonicalRequest));
		byte[] key = hmac(("AWS4" + secretAccessKey).getBytes(StandardCharsets.UTF_8), DATE_STAMP.format(now));
		key = hmac(key, region);
		key = hmac(key, SERVICE);
		key = hmac(key, "aws4_request");
		return HexFormat.of().formatHex(hmac(key, stringToSign));
	}

	/**
	 * S3 규칙의 URI 인코딩. 영문·숫자와 -_.~만 그대로 두고, 키 경로에서는 /도 그대로 둔다.
	 */
	private static String encode(String value, boolean keepSlash) {
		StringBuilder builder = new StringBuilder();
		for (byte b : value.getBytes(StandardCharsets.UTF_8)) {
			char c = (char) (b & 0xff);
			if ((c >= 'A' && c <= 'Z') || (c >= 'a' && c <= 'z') || (c >= '0' && c <= '9')
					|| c == '-' || c == '_' || c == '.' || c == '~' || (keepSlash && c == '/')) {
				builder.append(c);
			} else {
				builder.append('%').append(String.format("%02X", b & 0xff));
			}
		}
		return builder.toString();
	}

	private static String sha256Hex(String value) {
		try {
			MessageDigest digest = MessageDigest.getInstance("SHA-256");
			return HexFormat.of().formatHex(digest.digest(value.getBytes(StandardCharsets.UTF_8)));
		} catch (GeneralSecurityException exception) {
			throw new IllegalStateException("SHA-256을 사용할 수 없습니다.", exception);
		}
	}

	private static byte[] hmac(byte[] key, String data) {
		try {
			Mac mac = Mac.getInstance("HmacSHA256");
			mac.init(new SecretKeySpec(key, "HmacSHA256"));
			return mac.doFinal(data.getBytes(StandardCharsets.UTF_8));
		} catch (GeneralSecurityException exception) {
			throw new IllegalStateException("HmacSHA256을 사용할 수 없습니다.", exception);
		}
	}

	private static String trimTrailingSlash(String url) {
		return url.endsWith("/") ? url.substring(0, url.length() - 1) : url;
	}

	record SignedRequest(URI uri, Map<String, String> headers) {
	}

}
