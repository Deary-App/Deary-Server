package com.deary.server.domain.push.service;

import com.deary.server.domain.ai.event.AiNudgeEvent;
import com.deary.server.domain.comment.event.DiaryCommentCreatedEvent;
import com.deary.server.domain.correction.event.AiCorrectionFailedEvent;
import com.deary.server.domain.correction.event.CorrectionCompletedEvent;
import com.deary.server.domain.correction.event.CorrectionReactionCreatedEvent;
import com.deary.server.domain.diary.event.DiaryCreatedEvent;
import com.deary.server.domain.group.service.GroupDiaryRecipient;
import com.deary.server.domain.message.event.MessageSentEvent;
import com.deary.server.domain.group.service.GroupService;
import com.deary.server.domain.notification.entity.Notification;
import com.deary.server.domain.notification.entity.NotificationType;
import com.deary.server.domain.notification.service.NotificationService;
import com.deary.server.domain.notification.service.NotificationSettingService;
import com.deary.server.domain.profile.entity.Profile;
import com.deary.server.domain.profile.service.ProfileService;
import com.deary.server.domain.push.client.ExpoPushClient;
import com.deary.server.domain.push.client.ExpoPushClient.ExpoPushMessage;
import com.deary.server.domain.push.client.ExpoPushClient.SendResult;
import com.deary.server.domain.push.entity.PushToken;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * 교정 도착·고마워요·댓글·답글·그룹 새 기록·쪽지·AI 교정 실패·AI 교정 안내를 받는 사람의 기기로 푸시 알림을 보낸다. 커밋된 뒤 따로 보내서 실패해도 원래 요청에는 영향이 없다.
 * 모든 알림을 먼저 알림함에 쌓고, 교정 도착·고마워요·댓글·답글·쪽지는 받는 사람이 그 종류의 푸시를 켜 둔 경우에만 보낸다.
 * data.type과 diaryId로 앱이 알림을 눌렀을 때 열 화면을 정한다.
 */
@Slf4j
@Component
@RequiredArgsConstructor
@EnableConfigurationProperties(PushProperties.class)
public class PushNotificationListener {

	private static final String TYPE_CORRECTION = "CORRECTION";
	private static final String TYPE_CORRECTION_REACTION = "CORRECTION_REACTION";
	private static final String TYPE_AI_CORRECTION_FAILED = "AI_CORRECTION_FAILED";
	private static final String TYPE_AI_NUDGE = "AI_NUDGE";
	private static final String TYPE_COMMENT = "COMMENT";
	private static final String TYPE_COMMENT_REPLY = "COMMENT_REPLY";
	private static final String TYPE_GROUP_DIARY = "GROUP_DIARY";
	private static final String TYPE_MESSAGE = "MESSAGE";
	private static final int EXPO_BATCH_SIZE = 100;

	private final PushTokenService pushTokenService;
	private final PushTicketService pushTicketService;
	private final ProfileService profileService;
	private final ExpoPushClient expoPushClient;
	private final NotificationService notificationService;
	private final NotificationSettingService notificationSettingService;
	private final PushProperties pushProperties;
	private final GroupService groupService;

	@Async
	@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
	public void notifyCorrectionCompleted(CorrectionCompletedEvent event) {
		if (!registerNotification(Notification.createCorrection(
				event.authorId(), event.correctorId(), event.diaryId(), event.correctionId()))) {
			return;
		}
		String name = event.isAi() ? event.aiName() : nickname(event.correctorId());
		send(event.authorId(), name, null, PushMessage.CORRECTION_COMPLETED,
				Map.of("type", TYPE_CORRECTION, "diaryId", event.diaryId()));
	}

	/**
	 * 내 기록에 댓글이 달리면 기록 작성자에게, 답글이면 원댓글 작성자에게도 알린다. 자기 댓글은 알리지 않는다.
	 * 기록 작성자가 원댓글 작성자이기도 하면 답글 알림 하나만 쌓는다. 답글 푸시는 새 앱 버전 기기에만 보내고,
	 * 답글을 모르는 옛 앱 기기에는 예전처럼 댓글 푸시를 보낸다.
	 */
	@Async
	@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
	public void notifyCommentCreated(DiaryCommentCreatedEvent event) {
		Long parentAuthorId = event.parentAuthorId();
		boolean notifyReply = parentAuthorId != null && !parentAuthorId.equals(event.commenterId());
		if (notifyReply && registerNotification(Notification.createCommentReply(
				parentAuthorId, event.commenterId(), event.diaryId(), event.commentId()))) {
			sendNewType(parentAuthorId, nickname(event.commenterId()), event.content(), PushMessage.COMMENT_REPLIED,
					Map.of("type", TYPE_COMMENT_REPLY, "diaryId", event.diaryId(), "commentId", event.commentId(),
							"parentCommentId", event.parentCommentId()));
		}
		if (event.diaryAuthorId().equals(event.commenterId())) {
			return;
		}
		if (notifyReply && event.diaryAuthorId().equals(parentAuthorId)) {
			if (allowsPush(event.diaryAuthorId(), NotificationType.COMMENT)) {
				send(event.diaryAuthorId(), nickname(event.commenterId()), event.content(), PushMessage.COMMENT_CREATED,
						Map.of("type", TYPE_COMMENT, "diaryId", event.diaryId(), "commentId", event.commentId()),
						AppVersions.OLD);
			}
			return;
		}
		if (!registerNotification(Notification.createComment(
				event.diaryAuthorId(), event.commenterId(), event.diaryId(), event.commentId()))) {
			return;
		}
		send(event.diaryAuthorId(), nickname(event.commenterId()), event.content(), PushMessage.COMMENT_CREATED,
				Map.of("type", TYPE_COMMENT, "diaryId", event.diaryId(), "commentId", event.commentId()));
	}

	/**
	 * 그룹에 공개한 기록이 새로 올라오면 그 그룹들의 멤버에게 알린다(작성자·서로 차단한 사람·정지된 사람 제외, 사람당 1건).
	 * 모두 알림함에 쌓고, 푸시는 알림 설정의 그룹 새 기록 전체 설정과 그 그룹 알림을 모두 켜 둔 사람의 새 앱 버전 기기에만 100건씩 나눠 보낸다. 자동 검수 결과와 상관없이 바로 보낸다.
	 */
	@Async
	@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
	public void notifyGroupDiaryCreated(DiaryCreatedEvent event) {
		List<GroupDiaryRecipient> recipients;
		try {
			recipients = groupService.findAllGroupDiaryRecipient(event.diaryId(), event.authorId());
		} catch (RuntimeException exception) {
			log.warn("그룹 새 기록 알림 대상 조회 실패 diaryId={} error={}", event.diaryId(), exception.getClass().getSimpleName());
			return;
		}
		if (recipients.isEmpty()) {
			return;
		}
		Map<Long, GroupDiaryRecipient> pushTargets = new HashMap<>();
		for (GroupDiaryRecipient recipient : recipients) {
			boolean allowed = registerNotification(Notification.createGroupDiary(
					recipient.userId(), event.authorId(), event.diaryId(), recipient.groupId()));
			if (allowed && recipient.diaryNotification()) {
				pushTargets.put(recipient.userId(), recipient);
			}
		}
		sendGroupDiary(event, pushTargets);
	}

	/**
	 * 쪽지가 도착하면 받는 사람에게 알린다. 푸시에는 내용을 넣지 않고, 새 앱 버전 기기에만 보낸다.
	 */
	@Async
	@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
	public void notifyMessageSent(MessageSentEvent event) {
		if (!registerNotification(Notification.createMessage(event.recipientId(), event.senderId(), event.messageId()))) {
			return;
		}
		sendNewType(event.recipientId(), nickname(event.senderId()), null, PushMessage.MESSAGE_RECEIVED,
				Map.of("type", TYPE_MESSAGE, "senderId", event.senderId(), "messageId", event.messageId()));
	}

	@Async
	@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
	public void notifyAiNudge(AiNudgeEvent event) {
		registerNotification(Notification.createAiNudge(event.userId(), event.diaryId()));
		send(event.userId(), null, null, PushMessage.AI_NUDGE,
				Map.of("type", TYPE_AI_NUDGE, "diaryId", event.diaryId()));
	}

	@Async
	@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
	public void notifyAiCorrectionFailed(AiCorrectionFailedEvent event) {
		registerNotification(Notification.createAiCorrectionFailed(event.authorId(), event.diaryId()));
		send(event.authorId(), null, null, PushMessage.AI_CORRECTION_FAILED,
				Map.of("type", TYPE_AI_CORRECTION_FAILED, "diaryId", event.diaryId()));
	}

	@Async
	@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
	public void notifyCorrectionReactionCreated(CorrectionReactionCreatedEvent event) {
		if (!registerNotification(Notification.createCorrectionReaction(
				event.correctorId(), event.senderId(), event.diaryId()))) {
			return;
		}
		send(event.correctorId(), nickname(event.senderId()), null, PushMessage.CORRECTION_THANKED,
				Map.of("type", TYPE_CORRECTION_REACTION, "diaryId", event.diaryId()));
	}

	/**
	 * 알림함에 쌓고, 받는 사람이 이 종류의 푸시를 켜 두었는지 돌려준다. 알림함 저장이 실패해도 푸시는 보내지만,
	 * 설정을 확인하지 못하면 끈 사람에게 가지 않도록 보내지 않는다.
	 */
	private boolean registerNotification(Notification notification) {
		try {
			notificationService.registerNotification(notification);
		} catch (RuntimeException exception) {
			log.warn("알림함 저장 실패 type={} recipientId={} error={}", notification.getType(), notification.getUserId(),
					exception.getClass().getSimpleName());
		}
		return allowsPush(notification.getUserId(), notification.getType());
	}

	private boolean allowsPush(Long userId, NotificationType type) {
		try {
			return notificationSettingService.allowsPush(userId, type);
		} catch (RuntimeException exception) {
			log.warn("알림 설정 조회 실패 type={} recipientId={} error={}", type, userId, exception.getClass().getSimpleName());
			return false;
		}
	}

	private void send(Long recipientId, String name, String content, PushMessage message, Map<String, Object> data) {
		send(recipientId, name, content, message, data, AppVersions.ALL);
	}

	/**
	 * 옛 앱이 모르는 새 종류 푸시. 기준 앱 버전(push.new-type-min-app-version) 이상인 기기에만 보낸다.
	 */
	private void sendNewType(Long recipientId, String name, String content, PushMessage message, Map<String, Object> data) {
		send(recipientId, name, content, message, data, AppVersions.NEW);
	}

	private void send(Long recipientId, String name, String content, PushMessage message, Map<String, Object> data,
			AppVersions versions) {
		if (!expoPushClient.enabled()) {
			return;
		}
		try {
			List<PushToken> tokens = pushTokenService.findAllPushToken(recipientId).stream()
					.filter(token -> versions.includes(pushProperties.supportsNewType(token.getAppVersion())))
					.toList();
			if (tokens.isEmpty()) {
				return;
			}
			List<ExpoPushMessage> messages = tokens.stream()
					.map(token -> new ExpoPushMessage(
							token.getToken(),
							message.title(token.getLanguage(), name, null),
							message.body(token.getLanguage(), name, null, content),
							data,
							"default"))
					.toList();
			SendResult result = expoPushClient.send(messages);
			pushTokenService.removeAllExpiredPushToken(result.expiredTokens());
			pushTicketService.registerAllPushTicket(result.acceptedTickets());
			log.info("푸시 알림 전송 type={} recipientId={} devices={} expired={}",
					data.get("type"), recipientId, messages.size(), result.expiredTokens().size());
		} catch (RuntimeException exception) {
			log.warn("푸시 알림 전송 실패 type={} recipientId={} error={}", data.get("type"), recipientId, exception.getClass().getSimpleName());
		}
	}

	private void sendGroupDiary(DiaryCreatedEvent event, Map<Long, GroupDiaryRecipient> pushTargets) {
		if (!expoPushClient.enabled() || pushTargets.isEmpty()) {
			return;
		}
		try {
			String name = nickname(event.authorId());
			List<ExpoPushMessage> messages = pushTokenService.findAllPushToken(pushTargets.keySet()).stream()
					.filter(token -> pushProperties.supportsNewType(token.getAppVersion()))
					.map(token -> {
						GroupDiaryRecipient recipient = pushTargets.get(token.getUser().getId());
						return new ExpoPushMessage(
								token.getToken(),
								PushMessage.GROUP_DIARY_CREATED.title(token.getLanguage(), name, recipient.groupName()),
								PushMessage.GROUP_DIARY_CREATED.body(token.getLanguage(), name, recipient.groupName(), null),
								Map.of("type", TYPE_GROUP_DIARY, "diaryId", event.diaryId(), "groupId", recipient.groupId()),
								"default");
					})
					.toList();
			int expired = 0;
			int failedBatches = 0;
			// 한 묶음이 실패해도 나머지 묶음은 보낸다. 보낸 뒤 정리(만료 토큰 삭제·티켓 저장)가 실패해도 다시 보내지 않는다.
			for (int from = 0; from < messages.size(); from += EXPO_BATCH_SIZE) {
				SendResult result;
				try {
					result = expoPushClient.send(messages.subList(from, Math.min(from + EXPO_BATCH_SIZE, messages.size())));
				} catch (RuntimeException exception) {
					failedBatches++;
					log.warn("푸시 알림 묶음 전송 실패 type={} diaryId={} from={} error={}", TYPE_GROUP_DIARY, event.diaryId(),
							from, exception.getClass().getSimpleName());
					continue;
				}
				expired += result.expiredTokens().size();
				try {
					pushTokenService.removeAllExpiredPushToken(result.expiredTokens());
					pushTicketService.registerAllPushTicket(result.acceptedTickets());
				} catch (RuntimeException exception) {
					log.warn("푸시 알림 전송 뒤 정리 실패 type={} diaryId={} from={} error={}", TYPE_GROUP_DIARY,
							event.diaryId(), from, exception.getClass().getSimpleName());
				}
			}
			log.info("푸시 알림 전송 type={} diaryId={} recipients={} devices={} expired={} failedBatches={}",
					TYPE_GROUP_DIARY, event.diaryId(), pushTargets.size(), messages.size(), expired, failedBatches);
		} catch (RuntimeException exception) {
			log.warn("푸시 알림 전송 실패 type={} diaryId={} error={}", TYPE_GROUP_DIARY, event.diaryId(),
					exception.getClass().getSimpleName());
		}
	}

	/**
	 * 푸시 문구에 넣을 닉네임. 조회에 실패해도 다른 수신자의 알림이 막히지 않도록 이름 없는 문구로 보낸다(null).
	 */
	private String nickname(Long userId) {
		try {
			Profile profile = profileService.findAllProfileById(List.of(userId)).get(userId);
			return profile == null ? null : profile.getNickname();
		} catch (RuntimeException exception) {
			log.warn("푸시 닉네임 조회 실패 userId={} error={}", userId, exception.getClass().getSimpleName());
			return null;
		}
	}

	/**
	 * 푸시를 보낼 기기. 새 종류 푸시를 아는 새 앱(기준 앱 버전 이상)과 모르는 옛 앱을 나눈다.
	 */
	private enum AppVersions {

		ALL, NEW, OLD;

		boolean includes(boolean supportsNewType) {
			return switch (this) {
				case ALL -> true;
				case NEW -> supportsNewType;
				case OLD -> !supportsNewType;
			};
		}

	}

}
