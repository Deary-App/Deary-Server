package com.deary.server.domain.notification.service;

import java.time.Duration;
import java.time.Instant;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 매일 새벽 4시(한국시간)에 보관 기간(notification.retention-days)이 지난 알림을 지운다.
 * 서버가 여러 대여도 지운 뒤의 결과는 같다.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class NotificationCleanupScheduler {

	private final NotificationService notificationService;
	private final NotificationProperties notificationProperties;

	@Scheduled(cron = "0 0 4 * * *", zone = "Asia/Seoul")
	public void removeExpiredNotifications() {
		try {
			Instant before = Instant.now().minus(Duration.ofDays(notificationProperties.retentionDays()));
			int removed = notificationService.removeAllNotificationCreatedBefore(before);
			if (removed > 0) {
				log.info("보관 기간이 지난 알림 정리 removed={}", removed);
			}
		} catch (RuntimeException exception) {
			log.warn("알림 정리 실패 error={}", exception.getClass().getSimpleName());
		}
	}

}
