package com.deary.server.domain.message.event;

/**
 * 쪽지를 보냈다. 받는 사람에게 쪽지 알림을 보낸다(푸시에는 내용을 넣지 않는다).
 */
public record MessageSentEvent(
		Long messageId,
		Long senderId,
		Long recipientId
) {
}
