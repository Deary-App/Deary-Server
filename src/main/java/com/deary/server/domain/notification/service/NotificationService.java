package com.deary.server.domain.notification.service;

import com.deary.server.domain.correction.service.CorrectionService;
import com.deary.server.domain.notification.dto.response.NotificationFindAllResponse;
import com.deary.server.domain.notification.dto.response.NotificationUnreadCountFindResponse;
import com.deary.server.domain.notification.entity.Notification;
import com.deary.server.domain.notification.exception.NotificationErrorCode;
import com.deary.server.domain.notification.repository.NotificationRepository;
import com.deary.server.domain.profile.entity.Profile;
import com.deary.server.domain.profile.service.ProfileService;
import com.deary.server.domain.push.entity.AdminPushNotification;
import com.deary.server.domain.push.entity.PushLanguage;
import com.deary.server.domain.push.service.AdminPushService;
import com.deary.server.global.exception.CustomException;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 홈 알림함. 서비스 알림이 생길 때마다 받는 사람의 알림함에 쌓고, 푸시 수신 설정과 상관없이 남긴다.
 */
@Service
@RequiredArgsConstructor
@EnableConfigurationProperties(NotificationProperties.class)
public class NotificationService {

	private final NotificationRepository notificationRepository;
	private final ProfileService profileService;
	private final CorrectionService correctionService;
	private final AdminPushService adminPushService;

	@Transactional
	public void registerNotification(Notification notification) {
		notificationRepository.save(notification);
	}

	/**
	 * 운영자 공지·광고를 받은 사람마다 알림함에 쌓는다. 언어는 그 사람이 받은 기기 언어다.
	 */
	@Transactional
	public void registerAllAnnouncement(Long adminPushNotificationId, Map<Long, PushLanguage> languagesByUserId) {
		notificationRepository.saveAll(languagesByUserId.entrySet().stream()
				.map(entry -> Notification.createAnnouncement(entry.getKey(), adminPushNotificationId, entry.getValue()))
				.toList());
	}

	@Transactional(readOnly = true)
	public NotificationFindAllResponse findAllNotification(Long userId, Long cursor, int size) {
		List<Notification> fetched = notificationRepository.findAllNotification(userId, cursor, Limit.of(size + 1));
		boolean hasNext = fetched.size() > size;
		List<Notification> notifications = hasNext ? fetched.subList(0, size) : fetched;
		Map<Long, Profile> profiles = profileService.findAllProfileById(notifications.stream()
				.map(Notification::getActorId).filter(Objects::nonNull).distinct().toList());
		Map<Long, String> aiNames = correctionService.findAllAiName(notifications.stream()
				.filter(notification -> notification.getActorId() == null)
				.map(Notification::getCorrectionId).filter(Objects::nonNull).toList());
		Map<Long, AdminPushNotification> announcements = adminPushService.findAllAdminPushNotification(notifications.stream()
				.map(Notification::getAdminPushNotificationId).filter(Objects::nonNull).distinct().toList());
		return new NotificationFindAllResponse(
				notifications.stream().map(notification -> toItem(notification, profiles, aiNames, announcements)).toList(),
				hasNext ? notifications.getLast().getId() : null);
	}

	@Transactional(readOnly = true)
	public NotificationUnreadCountFindResponse findUnreadCount(Long userId) {
		return new NotificationUnreadCountFindResponse(notificationRepository.countUnreadNotification(userId));
	}

	/**
	 * 알림 하나를 읽음으로 바꾼다. 이미 읽었어도 성공으로 본다.
	 */
	@Transactional
	public void modifyNotificationRead(Long userId, Long notificationId) {
		if (notificationRepository.updateNotificationRead(userId, notificationId, Instant.now()) == 0
				&& !notificationRepository.existsNotificationByIdAndUserId(notificationId, userId)) {
			throw new CustomException(NotificationErrorCode.NOTIFICATION_NOT_FOUND);
		}
	}

	@Transactional
	public void modifyAllNotificationRead(Long userId) {
		notificationRepository.updateAllNotificationRead(userId, Instant.now());
	}

	/**
	 * 이 시각보다 먼저 쌓인 알림을 모두 지운다.
	 */
	@Transactional
	public int removeAllNotificationCreatedBefore(Instant before) {
		return notificationRepository.deleteAllNotificationByCreatedAtBefore(before);
	}

	private NotificationFindAllResponse.NotificationItem toItem(Notification notification, Map<Long, Profile> profiles,
			Map<Long, String> aiNames, Map<Long, AdminPushNotification> announcements) {
		Profile profile = notification.getActorId() == null ? null : profiles.get(notification.getActorId());
		AdminPushNotification announcement = notification.getAdminPushNotificationId() == null
				? null : announcements.get(notification.getAdminPushNotificationId());
		PushLanguage language = notification.getLanguage();
		return new NotificationFindAllResponse.NotificationItem(
				notification.getId(),
				notification.getType(),
				profile == null ? null : new NotificationFindAllResponse.Actor(
						profile.getUserId(), profile.getNickname(), profileService.profileImageUrl(profile)),
				notification.getActorId() == null && notification.getCorrectionId() != null
						? aiNames.get(notification.getCorrectionId()) : null,
				notification.getDiaryId(),
				notification.getCommentId(),
				notification.getGroupId(),
				announcement == null || language == null ? null
						: adminPushService.title(language, announcement.title(language), announcement.isAdvertising()),
				announcement == null || language == null ? null
						: adminPushService.body(language, announcement.body(language), announcement.isAdvertising()),
				announcement == null ? null : announcement.getLink(),
				notification.isRead(),
				notification.getCreatedAt());
	}

}
