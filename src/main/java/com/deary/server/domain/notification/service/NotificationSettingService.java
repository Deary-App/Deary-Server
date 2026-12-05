package com.deary.server.domain.notification.service;

import com.deary.server.domain.notification.dto.request.NotificationSettingModifyRequest;
import com.deary.server.domain.notification.dto.response.NotificationSettingFindResponse;
import com.deary.server.domain.notification.entity.NotificationSetting;
import com.deary.server.domain.notification.entity.NotificationType;
import com.deary.server.domain.notification.repository.NotificationSettingRepository;
import com.deary.server.domain.user.service.UserService;
import com.deary.server.global.exception.CommonErrorCode;
import com.deary.server.global.exception.CustomException;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 알림 종류별 푸시 수신 설정. 저장한 적이 없으면 모두 켜진 것으로 본다. 그룹 새 기록 알림은 전체 설정과 그룹마다 정한 설정이 모두 켜져야 푸시한다.
 */
@Service
@RequiredArgsConstructor
public class NotificationSettingService {

	private final NotificationSettingRepository notificationSettingRepository;
	private final UserService userService;

	@Transactional(readOnly = true)
	public NotificationSettingFindResponse findNotificationSetting(Long userId) {
		return NotificationSettingFindResponse.from(findOrDefault(userId));
	}

	@Transactional
	public NotificationSettingFindResponse modifyNotificationSetting(Long userId, NotificationSettingModifyRequest request) {
		userService.findUser(userId);
		NotificationSetting setting = notificationSettingRepository.findById(userId)
				.orElseGet(() -> NotificationSetting.createDefault(userId));
		setting.modify(request.correction(), request.comment(), request.commentReply(), request.groupDiary(),
				request.message());
		try {
			notificationSettingRepository.saveAndFlush(setting);
		} catch (DataIntegrityViolationException exception) {
			// 처음 저장하는 요청이 동시에 두 번 오면 한 건만 저장된다.
			throw new CustomException(CommonErrorCode.CONFLICT);
		}
		return NotificationSettingFindResponse.from(setting);
	}

	@Transactional(readOnly = true)
	public boolean allowsPush(Long userId, NotificationType type) {
		return findOrDefault(userId).allowsPush(type);
	}

	private NotificationSetting findOrDefault(Long userId) {
		return notificationSettingRepository.findById(userId)
				.orElseGet(() -> NotificationSetting.createDefault(userId));
	}

}
