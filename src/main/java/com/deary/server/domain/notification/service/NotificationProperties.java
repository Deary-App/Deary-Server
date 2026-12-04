package com.deary.server.domain.notification.service;

import jakarta.validation.constraints.Min;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * @param retentionDays 알림함에 알림을 남겨 두는 날 수. 지나면 정리 스케줄러가 지운다. 0 이하면 모든 알림이 지워지므로 1 이상만 받는다
 */
@Validated
@ConfigurationProperties(prefix = "notification")
public record NotificationProperties(
		@Min(value = 1, message = "notification.retention-days는 1 이상이어야 합니다.")
		int retentionDays
) {
}
