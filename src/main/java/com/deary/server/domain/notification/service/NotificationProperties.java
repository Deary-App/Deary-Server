package com.deary.server.domain.notification.service;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * @param retentionDays 알림함에 알림을 남겨 두는 날 수. 지나면 정리 스케줄러가 지운다
 */
@ConfigurationProperties(prefix = "notification")
public record NotificationProperties(
		int retentionDays
) {
}
