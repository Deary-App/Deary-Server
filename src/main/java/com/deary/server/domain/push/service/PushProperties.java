package com.deary.server.domain.push.service;

import java.math.BigInteger;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * @param newTypeMinAppVersion 옛 앱이 모르는 새 종류 푸시(답글 등)를 보낼 최소 앱 버전(예: 1.5.0). 비우면 새 종류 푸시는 보내지 않고 알림함에만 쌓는다
 */
@ConfigurationProperties(prefix = "push")
public record PushProperties(
		String newTypeMinAppVersion
) {

	/**
	 * 이 앱 버전 기기에 새 종류 푸시를 보낼 수 있는지. 기준이 없거나 앱 버전을 모르면(옛 앱) 보내지 않는다.
	 */
	public boolean supportsNewType(String appVersion) {
		if (newTypeMinAppVersion == null || newTypeMinAppVersion.isBlank() || appVersion == null || appVersion.isBlank()) {
			return false;
		}
		BigInteger[] version = parse(appVersion);
		BigInteger[] min = parse(newTypeMinAppVersion);
		for (int i = 0; i < Math.max(version.length, min.length); i++) {
			BigInteger left = i < version.length ? version[i] : BigInteger.ZERO;
			BigInteger right = i < min.length ? min[i] : BigInteger.ZERO;
			int compared = left.compareTo(right);
			if (compared != 0) {
				return compared > 0;
			}
		}
		return true;
	}

	/**
	 * "1.5.0"처럼 점으로 나눈 숫자. 각 자리 앞쪽 숫자만 자르지 않고 읽고, 숫자가 없으면 0으로 본다.
	 */
	private static BigInteger[] parse(String version) {
		String[] parts = version.strip().split("\\.");
		BigInteger[] numbers = new BigInteger[parts.length];
		for (int i = 0; i < parts.length; i++) {
			String digits = parts[i].replaceFirst("^(\\d*).*$", "$1");
			numbers[i] = digits.isEmpty() ? BigInteger.ZERO : new BigInteger(digits);
		}
		return numbers;
	}

}
