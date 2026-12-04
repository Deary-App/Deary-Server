package com.deary.server.domain.message.service;

import com.deary.server.domain.message.entity.MessageSendStatus;
import com.deary.server.domain.message.repository.MessageRepository;
import java.time.LocalDate;
import java.time.ZoneId;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 쪽지를 보낼 수 있는지 판단한다. 프로필 조회에서도 쓰므로 다른 서비스에 기대지 않고 저장소만 본다.
 * 차단·정지 여부는 부르는 쪽에서 확인한다.
 */
@Service
@RequiredArgsConstructor
public class MessageEligibilityService {

	public static final int DAILY_LIMIT = 3;
	private static final ZoneId SERVICE_ZONE = ZoneId.of("Asia/Seoul");

	private final MessageRepository messageRepository;

	/**
	 * 상대가 나에게 쪽지를 보낸 적이 있으면 답장할 수 있다. 없으면 교류가 있을 때 처음 1통만 보낼 수 있고,
	 * 답장이 올 때까지 더 보낼 수 없다.
	 */
	@Transactional(readOnly = true)
	public MessageSendStatus findMessageSendStatus(Long senderId, Long recipientId) {
		if (messageRepository.existsMessageBySenderIdAndRecipientId(recipientId, senderId)) {
			return MessageSendStatus.SENDABLE;
		}
		if (messageRepository.existsMessageBySenderIdAndRecipientId(senderId, recipientId)) {
			return MessageSendStatus.WAITING_REPLY;
		}
		return hasInteraction(senderId, recipientId) ? MessageSendStatus.SENDABLE : MessageSendStatus.NO_INTERACTION;
	}

	/**
	 * 오늘(한국시간) 더 보낼 수 있는 쪽지 수. 모든 상대에게 보낸 쪽지와 답장을 합쳐 센다.
	 */
	@Transactional(readOnly = true)
	public int findRemainingCount(Long senderId) {
		long sent = messageRepository.countMessageBySenderIdAndCreatedAtGreaterThanEqual(senderId,
				LocalDate.now(SERVICE_ZONE).atStartOfDay(SERVICE_ZONE).toInstant());
		return (int) Math.max(0, DAILY_LIMIT - sent);
	}

	/**
	 * 교류: 사람 교정을 주고받았거나, 서로의 기록에 좋아요를 눌렀거나, 답글로 이야기한 적이 있다. 하나만 있어도 된다.
	 */
	private boolean hasInteraction(Long userId, Long otherUserId) {
		return messageRepository.existsHumanCorrectionBetween(userId, otherUserId)
				|| (messageRepository.existsDiaryLikeTo(userId, otherUserId)
						&& messageRepository.existsDiaryLikeTo(otherUserId, userId))
				|| messageRepository.existsCommentReplyBetween(userId, otherUserId);
	}

}
