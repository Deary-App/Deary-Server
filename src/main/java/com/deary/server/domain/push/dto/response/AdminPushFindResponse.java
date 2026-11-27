package com.deary.server.domain.push.dto.response;

import com.deary.server.domain.push.entity.AdminPushNotification;
import com.deary.server.domain.push.entity.AdminPushStatus;
import com.deary.server.domain.push.entity.AdminPushTargetType;
import com.deary.server.domain.push.entity.PushLanguage;
import java.time.Instant;
import java.util.List;

/**
 * 운영자 푸시 한 건의 기록. 문구는 운영자가 입력한 그대로다((광고)·수신 거부 안내를 붙이기 전).
 * 결과 수는 보내기를 마친(SENT) 뒤에 채워진다.
 */
public record AdminPushFindResponse(
		Long notificationId,
		AdminPushTargetType targetType,
		List<Long> targetUserIds,
		Long targetGroupId,
		boolean advertising,
		String link,
		List<Message> messages,
		AdminPushStatus status,
		int recipientCount,
		int deviceCount,
		int acceptedCount,
		int expiredCount,
		int failedCount,
		Instant createdAt,
		Instant sentAt
) {

	public static AdminPushFindResponse from(AdminPushNotification notification) {
		return new AdminPushFindResponse(
				notification.getId(),
				notification.getTargetType(),
				notification.targetUserIdList(),
				notification.getTargetGroupId(),
				notification.isAdvertising(),
				notification.getLink(),
				notification.languages().stream()
						.map(language -> new Message(language, notification.title(language), notification.body(language)))
						.toList(),
				notification.getStatus(),
				notification.getRecipientCount(),
				notification.getDeviceCount(),
				notification.getAcceptedCount(),
				notification.getExpiredCount(),
				notification.getFailedCount(),
				notification.getCreatedAt(),
				notification.getSentAt()
		);
	}

	public record Message(
			PushLanguage language,
			String title,
			String body
	) {
	}

}
