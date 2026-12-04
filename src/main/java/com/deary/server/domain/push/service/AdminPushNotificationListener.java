package com.deary.server.domain.push.service;

import com.deary.server.domain.notification.service.NotificationService;
import com.deary.server.domain.push.client.ExpoPushClient;
import com.deary.server.domain.push.client.ExpoPushClient.ExpoPushMessage;
import com.deary.server.domain.push.client.ExpoPushClient.SendResult;
import com.deary.server.domain.push.entity.AdminPushNotification;
import com.deary.server.domain.push.entity.PushLanguage;
import com.deary.server.domain.push.entity.PushToken;
import com.deary.server.domain.push.event.AdminPushRequestedEvent;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * 저장된 운영자 푸시를 대상 기기에 보내고 결과 수를 기록에 남긴다. Expo는 한 번에 100건까지 받으므로 나눠 보내고,
 * 한 묶음이 실패해도 나머지 묶음은 계속 보낸다. data.type은 ANNOUNCEMENT이고, 링크가 있으면 data.link로 보낸다.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AdminPushNotificationListener {

	private static final String TYPE_ANNOUNCEMENT = "ANNOUNCEMENT";
	private static final int EXPO_BATCH_SIZE = 100;

	private final AdminPushService adminPushService;
	private final PushTokenService pushTokenService;
	private final PushTicketService pushTicketService;
	private final ExpoPushClient expoPushClient;
	private final NotificationService notificationService;

	@Async
	@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
	public void sendAdminPush(AdminPushRequestedEvent event) {
		Long notificationId = event.notificationId();
		try {
			AdminPushNotification notification = adminPushService.findAdminPushNotification(notificationId);
			List<PushToken> tokens = adminPushService.findAllRecipientPushToken(notification);
			Map<String, Object> data = data(notification);
			registerAnnouncement(notificationId, tokens);
			int accepted = 0;
			int expired = 0;
			int failed = 0;
			for (int from = 0; from < tokens.size(); from += EXPO_BATCH_SIZE) {
				List<ExpoPushMessage> messages = tokens.subList(from, Math.min(from + EXPO_BATCH_SIZE, tokens.size()))
						.stream()
						.map(token -> new ExpoPushMessage(
								token.getToken(),
								adminPushService.title(token.getLanguage(), notification.title(token.getLanguage()),
										notification.isAdvertising()),
								adminPushService.body(token.getLanguage(), notification.body(token.getLanguage()),
										notification.isAdvertising()),
								data,
								"default"))
						.toList();
				try {
					SendResult result = expoPushClient.send(messages);
					pushTokenService.removeAllExpiredPushToken(result.expiredTokens());
					pushTicketService.registerAllPushTicket(result.acceptedTickets());
					accepted += result.acceptedTickets().size();
					expired += result.expiredTokens().size();
					failed += messages.size() - result.acceptedTickets().size() - result.expiredTokens().size();
				} catch (RuntimeException exception) {
					failed += messages.size();
					log.warn("운영자 푸시 묶음 전송 실패 notificationId={} size={} error={}", notificationId, messages.size(),
							exception.getClass().getSimpleName());
				}
			}
			adminPushService.modifyAdminPushResult(notificationId, adminPushService.countRecipientUser(tokens),
					tokens.size(), accepted, expired, failed);
			log.info("운영자 푸시 전송 notificationId={} devices={} accepted={} expired={} failed={}",
					notificationId, tokens.size(), accepted, expired, failed);
		} catch (RuntimeException exception) {
			log.warn("운영자 푸시 전송 실패 notificationId={} error={}", notificationId, exception.getClass().getSimpleName());
			try {
				adminPushService.modifyAdminPushFailed(notificationId);
			} catch (RuntimeException ignored) {
				// 기록을 바꾸지 못해도 SENDING으로 남아 운영자가 확인할 수 있다.
			}
		}
	}

	/**
	 * 받는 사람마다 알림함에 쌓는다. 기기가 여러 대면 가장 나중에 등록한 기기의 언어로 남긴다. 실패해도 푸시는 보낸다.
	 */
	private void registerAnnouncement(Long notificationId, List<PushToken> tokens) {
		try {
			Map<Long, PushLanguage> languagesByUserId = new HashMap<>();
			tokens.stream()
					.sorted(Comparator.comparing(PushToken::getUpdatedAt))
					.forEach(token -> languagesByUserId.put(token.getUser().getId(), token.getLanguage()));
			notificationService.registerAllAnnouncement(notificationId, languagesByUserId);
		} catch (RuntimeException exception) {
			log.warn("운영자 푸시 알림함 저장 실패 notificationId={} error={}", notificationId, exception.getClass().getSimpleName());
		}
	}

	private Map<String, Object> data(AdminPushNotification notification) {
		Map<String, Object> data = new HashMap<>();
		data.put("type", TYPE_ANNOUNCEMENT);
		data.put("notificationId", notification.getId());
		if (notification.getLink() != null) {
			data.put("link", notification.getLink());
		}
		return data;
	}

}
