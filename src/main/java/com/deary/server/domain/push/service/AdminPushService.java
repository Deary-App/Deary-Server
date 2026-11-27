package com.deary.server.domain.push.service;

import com.deary.server.domain.group.service.GroupService;
import com.deary.server.domain.profile.entity.Profile;
import com.deary.server.domain.profile.service.ProfileService;
import com.deary.server.domain.push.client.ExpoPushClient;
import com.deary.server.domain.push.dto.request.AdminPushExclusionSaveRequest;
import com.deary.server.domain.push.dto.request.AdminPushSaveRequest;
import com.deary.server.domain.push.dto.response.AdminPushExclusionFindAllResponse;
import com.deary.server.domain.push.dto.response.AdminPushFindAllResponse;
import com.deary.server.domain.push.dto.response.AdminPushFindResponse;
import com.deary.server.domain.push.dto.response.AdminPushPreviewFindResponse;
import com.deary.server.domain.push.entity.AdminPushExclusion;
import com.deary.server.domain.push.entity.AdminPushNotification;
import com.deary.server.domain.push.entity.AdminPushTargetType;
import com.deary.server.domain.push.entity.PushLanguage;
import com.deary.server.domain.push.entity.PushToken;
import com.deary.server.domain.push.event.AdminPushRequestedEvent;
import com.deary.server.domain.push.exception.PushErrorCode;
import com.deary.server.domain.push.repository.AdminPushExclusionRepository;
import com.deary.server.domain.push.repository.AdminPushNotificationRepository;
import com.deary.server.domain.push.repository.PushTokenRepository;
import com.deary.server.domain.terms.entity.TermsType;
import com.deary.server.domain.terms.service.TermsService;
import com.deary.server.domain.user.service.UserService;
import com.deary.server.global.exception.CommonErrorCode;
import com.deary.server.global.exception.CustomException;
import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 운영자가 직접 보내는 푸시. 받을 사람·언어별 문구·광고 여부·링크를 발송마다 정하고, 발송 한 건마다 기록을 남긴다.
 * 정지된 사용자와 제외 목록의 사용자는 항상 빼고, 광고성 알림은 광고성 정보 알림(ADVERTISING)에 동의한 사람에게만
 * 한국 시간 8시~21시에만 보낸다. 실제 전송은 커밋된 뒤 {@link AdminPushNotificationListener}가 한다.
 */
@Service
@RequiredArgsConstructor
public class AdminPushService {

	private static final ZoneId SERVICE_ZONE = ZoneId.of("Asia/Seoul");
	private static final LocalTime ADVERTISING_START = LocalTime.of(8, 0);
	private static final LocalTime ADVERTISING_END = LocalTime.of(21, 0);
	private static final int HISTORY_SIZE = 50;

	private final AdminPushNotificationRepository adminPushNotificationRepository;
	private final AdminPushExclusionRepository adminPushExclusionRepository;
	private final PushTokenRepository pushTokenRepository;
	private final ExpoPushClient expoPushClient;
	private final TermsService termsService;
	private final GroupService groupService;
	private final UserService userService;
	private final ProfileService profileService;
	private final ApplicationEventPublisher eventPublisher;

	/**
	 * 보내기 전에 받을 사람·기기 수와 실제로 보낼 문구를 확인한다. 아무것도 저장하거나 보내지 않는다.
	 */
	@Transactional(readOnly = true)
	public AdminPushPreviewFindResponse findAdminPushPreview(AdminPushSaveRequest request) {
		validate(request);
		List<PushLanguage> languages = request.messages().stream().map(AdminPushSaveRequest.Message::language).toList();
		List<PushToken> tokens = findAllRecipientPushToken(request.targetType(), request.userIds(), request.groupId(),
				request.advertising(), languages);
		Map<PushLanguage, Long> deviceCounts = tokens.stream()
				.collect(Collectors.groupingBy(PushToken::getLanguage, Collectors.counting()));
		List<AdminPushPreviewFindResponse.LanguagePreview> previews = request.messages().stream()
				.map(message -> new AdminPushPreviewFindResponse.LanguagePreview(
						message.language(),
						deviceCounts.getOrDefault(message.language(), 0L).intValue(),
						title(message.language(), message.title(), request.advertising()),
						body(message.language(), message.body(), request.advertising())))
				.toList();
		return new AdminPushPreviewFindResponse(countRecipientUser(tokens), tokens.size(), previews);
	}

	/**
	 * 발송 기록을 남기고, 커밋된 뒤 따로 보낸다. 같은 requestKey로 다시 요청하면 새로 보내지 않고 처음 기록을 돌려준다.
	 */
	@Transactional
	public AdminPushFindResponse generateAdminPush(AdminPushSaveRequest request) {
		AdminPushNotification existing = adminPushNotificationRepository
				.findAdminPushNotificationByRequestKey(request.requestKey()).orElse(null);
		if (existing != null) {
			return AdminPushFindResponse.from(existing);
		}
		validate(request);
		AdminPushNotification notification = AdminPushNotification.create(request.requestKey(), request.targetType(),
				request.targetType() == AdminPushTargetType.USERS ? List.copyOf(new HashSet<>(request.userIds())) : null,
				request.targetType() == AdminPushTargetType.GROUP ? request.groupId() : null,
				request.advertising(), request.link());
		request.messages().forEach(message ->
				notification.putMessage(message.language(), message.title().strip(), message.body().strip()));
		try {
			adminPushNotificationRepository.saveAndFlush(notification);
		} catch (DataIntegrityViolationException exception) {
			// 같은 requestKey가 동시에 들어오면 한 건만 저장된다.
			throw new CustomException(CommonErrorCode.CONFLICT);
		}
		eventPublisher.publishEvent(new AdminPushRequestedEvent(notification.getId()));
		return AdminPushFindResponse.from(notification);
	}

	@Transactional(readOnly = true)
	public AdminPushFindAllResponse findAllAdminPush() {
		return new AdminPushFindAllResponse(adminPushNotificationRepository
				.findAllAdminPushNotificationByOrderByIdDesc(Limit.of(HISTORY_SIZE)).stream()
				.map(AdminPushFindResponse::from)
				.toList());
	}

	@Transactional(readOnly = true)
	public AdminPushNotification findAdminPushNotification(Long notificationId) {
		return adminPushNotificationRepository.findById(notificationId).orElseThrow();
	}

	/**
	 * 발송 기록의 조건으로 지금 받을 기기를 찾는다. 광고성 알림이면 그 사이 밤이 됐는지도 다시 확인한다.
	 */
	@Transactional(readOnly = true)
	public List<PushToken> findAllRecipientPushToken(AdminPushNotification notification) {
		return findAllRecipientPushToken(notification.getTargetType(), notification.targetUserIdList(),
				notification.getTargetGroupId(), notification.isAdvertising(), notification.languages());
	}

	@Transactional
	public void modifyAdminPushResult(Long notificationId, int recipientCount, int deviceCount, int acceptedCount,
			int expiredCount, int failedCount) {
		findAdminPushNotification(notificationId)
				.complete(recipientCount, deviceCount, acceptedCount, expiredCount, failedCount, Instant.now());
	}

	@Transactional
	public void modifyAdminPushFailed(Long notificationId) {
		findAdminPushNotification(notificationId).fail(Instant.now());
	}

	/**
	 * 광고성 알림이면 제목 앞에 (광고)를 붙인다.
	 */
	public String title(PushLanguage language, String title, boolean advertising) {
		if (!advertising) {
			return title;
		}
		return switch (language) {
			case KO -> "(광고) " + title;
			case JA -> "(広告) " + title;
			case EN -> "(Ad) " + title;
		};
	}

	/**
	 * 광고성 알림이면 본문 끝에 수신 거부 방법을 붙인다.
	 */
	public String body(PushLanguage language, String body, boolean advertising) {
		if (!advertising) {
			return body;
		}
		return body + switch (language) {
			case KO -> "\n수신 거부: 설정 > 약관 및 동의 관리";
			case JA -> "\n配信停止: 設定 > 規約と同意の管理";
			case EN -> "\nOpt out: Settings > Terms and consent";
		};
	}

	@Transactional(readOnly = true)
	public AdminPushExclusionFindAllResponse findAllAdminPushExclusion() {
		List<AdminPushExclusion> exclusions = adminPushExclusionRepository.findAllAdminPushExclusion();
		Map<Long, Profile> profiles = profileService.findAllProfileById(exclusions.stream()
				.map(exclusion -> exclusion.getUser().getId())
				.toList());
		return new AdminPushExclusionFindAllResponse(exclusions.stream()
				.map(exclusion -> {
					Long userId = exclusion.getUser().getId();
					Profile profile = profiles.get(userId);
					return new AdminPushExclusionFindAllResponse.Exclusion(userId,
							profile == null ? null : profile.getNickname(), exclusion.getMemo(), exclusion.getCreatedAt());
				})
				.toList());
	}

	/**
	 * 제외 목록에 넣는다. 이미 있으면 메모만 바꾼다.
	 */
	@Transactional
	public void registerAdminPushExclusion(Long userId, AdminPushExclusionSaveRequest request) {
		String memo = request.memo() == null || request.memo().isBlank() ? null : request.memo().strip();
		AdminPushExclusion existing = adminPushExclusionRepository.findAdminPushExclusionByUserId(userId).orElse(null);
		if (existing != null) {
			existing.updateMemo(memo);
			return;
		}
		try {
			adminPushExclusionRepository.saveAndFlush(AdminPushExclusion.create(userService.findUser(userId), memo));
		} catch (DataIntegrityViolationException exception) {
			throw new CustomException(CommonErrorCode.CONFLICT);
		}
	}

	/**
	 * 제외 목록에서 뺀다. 목록에 없어도 성공으로 본다.
	 */
	@Transactional
	public void removeAdminPushExclusion(Long userId) {
		adminPushExclusionRepository.deleteAdminPushExclusionByUserId(userId);
	}

	/**
	 * 받을 사람 수(기기가 여러 대여도 한 명).
	 */
	public int countRecipientUser(List<PushToken> tokens) {
		return (int) tokens.stream().map(token -> token.getUser().getId()).distinct().count();
	}

	private void validate(AdminPushSaveRequest request) {
		if (!expoPushClient.enabled()) {
			throw new CustomException(PushErrorCode.ADMIN_PUSH_UNAVAILABLE);
		}
		if (request.targetType() == AdminPushTargetType.USERS && (request.userIds() == null || request.userIds().isEmpty())
				|| request.targetType() == AdminPushTargetType.GROUP && request.groupId() == null) {
			throw new CustomException(PushErrorCode.ADMIN_PUSH_TARGET_REQUIRED);
		}
		Set<PushLanguage> languages = new HashSet<>();
		for (AdminPushSaveRequest.Message message : request.messages()) {
			if (!languages.add(message.language())) {
				throw new CustomException(PushErrorCode.ADMIN_PUSH_DUPLICATE_LANGUAGE);
			}
		}
		if (request.advertising() && !isAdvertisingAllowedNow()) {
			throw new CustomException(PushErrorCode.ADMIN_PUSH_ADVERTISING_NIGHT);
		}
	}

	private boolean isAdvertisingAllowedNow() {
		LocalTime now = ZonedDateTime.now(SERVICE_ZONE).toLocalTime();
		return !now.isBefore(ADVERTISING_START) && now.isBefore(ADVERTISING_END);
	}

	private List<PushToken> findAllRecipientPushToken(AdminPushTargetType targetType, List<Long> userIds, Long groupId,
			boolean advertising, List<PushLanguage> languages) {
		if (advertising && !isAdvertisingAllowedNow()) {
			return List.of();
		}
		List<PushToken> tokens = switch (targetType) {
			case ALL -> pushTokenRepository.findAllActivePushTokenByLanguageIn(languages);
			case USERS -> pushTokenRepository.findAllActivePushTokenByUserIdInAndLanguageIn(Set.copyOf(userIds), languages);
			case GROUP -> {
				List<Long> memberIds = groupService.findAllGroupMemberUserId(groupId);
				yield memberIds.isEmpty() ? List.of()
						: pushTokenRepository.findAllActivePushTokenByUserIdInAndLanguageIn(memberIds, languages);
			}
		};
		Set<Long> excluded = new HashSet<>(adminPushExclusionRepository.findAllExcludedUserId());
		Set<Long> agreed = advertising ? termsService.findAllAgreedUserId(TermsType.ADVERTISING) : null;
		return tokens.stream()
				.filter(token -> !excluded.contains(token.getUser().getId()))
				.filter(token -> agreed == null || agreed.contains(token.getUser().getId()))
				.toList();
	}

}
