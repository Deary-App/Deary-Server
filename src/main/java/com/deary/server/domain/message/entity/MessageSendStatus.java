package com.deary.server.domain.message.entity;

/**
 * 한 상대에게 지금 쪽지를 보낼 수 있는지. 하루 3통 제한은 따로 본다(remainingCount).
 */
public enum MessageSendStatus {

	/** 보낼 수 있다. 상대가 보낸 쪽지에 답장하거나, 교류가 있는 사람에게 처음 보낸다 */
	SENDABLE,
	/** 교류(사람 교정, 서로 좋아요, 답글)가 없어 보낼 수 없다 */
	NO_INTERACTION,
	/** 처음 보낸 쪽지에 답장이 올 때까지 더 보낼 수 없다 */
	WAITING_REPLY

}
