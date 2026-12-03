package com.deary.server.domain.push.service;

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
		int[] version = parse(appVersion);
		int[] min = parse(newTypeMinAppVersion);
		for (int i = 0; i < Math.max(version.length, min.length); i++) {
			int left = i < version.length ? version[i] : 0;
			int right = i < min.length ? min[i] : 0;
			if (left != right) {
				return left > right;
			}
		}
		return true;
	}

	/**
	 * "1.5.0"처럼 점으로 나눈 숫자. 각 자리 앞쪽 숫자만 읽고 숫자가 없으면 0으로 본다.
	 */
	private static int[] parse(String version) {
		String[] parts = version.strip().split("\\.");
		int[] numbers = new int[parts.length];
		for (int i = 0; i < parts.length; i++) {
			String digits = parts[i].replaceFirst("^(\\d*).*$", "$1");
			numbers[i] = digits.isEmpty() ? 0 : Integer.parseInt(digits.substring(0, Math.min(digits.length(), 9)));
		}
		return numbers;
	}

}
