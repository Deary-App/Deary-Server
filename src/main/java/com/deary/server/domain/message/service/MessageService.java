package com.deary.server.domain.message.service;

import com.deary.server.domain.block.service.BlockService;
import com.deary.server.domain.message.dto.request.MessageSaveRequest;
import com.deary.server.domain.message.dto.response.MessageFindAllResponse;
import com.deary.server.domain.message.dto.response.MessageThreadFindAllResponse;
import com.deary.server.domain.message.entity.Message;
import com.deary.server.domain.message.event.MessageSentEvent;
import com.deary.server.domain.message.exception.MessageErrorCode;
import com.deary.server.domain.message.repository.MessageRepository;
import com.deary.server.domain.profile.entity.Profile;
import com.deary.server.domain.profile.service.ProfileService;
import com.deary.server.domain.user.entity.User;
import com.deary.server.domain.user.service.UserService;
import com.deary.server.global.exception.CustomException;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 쪽지. 교류가 있는 사람에게 처음 1통을 보내고, 답장이 오면 이어서 주고받는다. 보낸 쪽지와 답장을 합쳐 하루 3통까지다.
 * 서로 차단했거나 정지된 사람과는 주고받을 수 없고, 쪽지함과 대화에서도 빠진다.
 */
@Service
@RequiredArgsConstructor
public class MessageService {

	private final MessageRepository messageRepository;
	private final MessageEligibilityService messageEligibilityService;
	private final BlockService blockService;
	private final UserService userService;
	private final ProfileService profileService;
	private final ApplicationEventPublisher eventPublisher;

	/**
	 * 같은 사람의 쪽지는 사용자 행을 잠가 한 번에 하나씩 보낸다. 하루 3통과 처음 1통 제한이 동시에 보낸 요청으로 넘치지 않는다.
	 */
	@Transactional
	public MessageFindAllResponse.MessageItem generateMessage(Long userId, Long recipientId, MessageSaveRequest request) {
		if (userId.equals(recipientId)) {
			throw new CustomException(MessageErrorCode.SELF_MESSAGE);
		}
		profileService.findProfile(userId);
		User sender = userService.findUserForUpdate(userId);
		User recipient = findCounterpart(userId, recipientId).getUser();
		switch (messageEligibilityService.findMessageSendStatus(userId, recipientId)) {
			case NO_INTERACTION -> throw new CustomException(MessageErrorCode.NO_INTERACTION);
			case WAITING_REPLY -> throw new CustomException(MessageErrorCode.WAITING_REPLY);
			case SENDABLE -> {
			}
		}
		if (messageEligibilityService.findRemainingCount(userId) <= 0) {
			throw new CustomException(MessageErrorCode.DAILY_LIMIT_EXCEEDED);
		}
		Message message = messageRepository.saveAndFlush(Message.create(sender, recipient, request.content().strip()));
		eventPublisher.publishEvent(new MessageSentEvent(message.getId(), userId, recipientId));
		return toItem(userId, message);
	}

	@Transactional(readOnly = true)
	public MessageThreadFindAllResponse findAllMessageThread(Long userId, Long cursor, int size) {
		List<MessageRepository.MessageThread> fetched = messageRepository.findAllMessageThread(userId, cursor,
				Limit.of(size + 1));
		boolean hasNext = fetched.size() > size;
		List<MessageRepository.MessageThread> threads = hasNext ? fetched.subList(0, size) : fetched;
		Map<Long, Message> lastMessages = messageRepository.findAllById(threads.stream()
						.map(MessageRepository.MessageThread::getLastMessageId).toList())
				.stream()
				.collect(Collectors.toMap(Message::getId, Function.identity()));
		Map<Long, Profile> profiles = profileService.findAllProfileById(threads.stream()
				.map(MessageRepository.MessageThread::getCounterpartId).toList());
		// 두 조회 사이에 상대가 탈퇴하면 마지막 쪽지가 함께 지워지므로 그 상대는 뺀다. 커서는 빼기 전 기준이다.
		return new MessageThreadFindAllResponse(
				threads.stream()
						.filter(thread -> lastMessages.containsKey(thread.getLastMessageId()))
						.map(thread -> {
							Message last = lastMessages.get(thread.getLastMessageId());
							return new MessageThreadFindAllResponse.Thread(
									toCounterpart(thread.getCounterpartId(), profiles.get(thread.getCounterpartId())),
									thread.getUnreadCount(),
									thread.getMessageCount(),
									last.isSentBy(userId),
									last.getCreatedAt());
						})
						.toList(),
				hasNext ? threads.getLast().getLastMessageId() : null);
	}

	/**
	 * 한 상대와 주고받은 쪽지와 지금 보낼 수 있는지. 처음 보내는 상대여도 조회할 수 있다(쪽지 쓰기 화면).
	 */
	@Transactional(readOnly = true)
	public MessageFindAllResponse findAllMessage(Long userId, Long otherUserId, Long cursor, int size) {
		if (userId.equals(otherUserId)) {
			throw new CustomException(MessageErrorCode.SELF_MESSAGE);
		}
		Profile counterpart = findCounterpart(userId, otherUserId);
		List<Message> fetched = messageRepository.findAllConversationMessage(userId, otherUserId, cursor,
				Limit.of(size + 1));
		boolean hasNext = fetched.size() > size;
		List<Message> messages = hasNext ? fetched.subList(0, size) : fetched;
		return new MessageFindAllResponse(
				toCounterpart(otherUserId, counterpart),
				messageEligibilityService.findMessageSendStatus(userId, otherUserId),
				messageEligibilityService.findRemainingCount(userId),
				messageRepository.countConversationMessage(userId, otherUserId),
				messages.stream().map(message -> toItem(userId, message)).toList(),
				hasNext ? messages.getLast().getId() : null);
	}

	/**
	 * 한 상대에게 받은 쪽지를 모두 읽음으로 바꾼다. 읽을 쪽지가 없어도 성공으로 본다.
	 */
	@Transactional
	public void modifyAllMessageRead(Long userId, Long otherUserId) {
		messageRepository.updateAllMessageRead(userId, otherUserId, Instant.now());
	}

	/**
	 * 쪽지를 주고받을 상대. 프로필이 없거나, 서로 차단했거나, 정지된 사람이면 MESSAGE_USER_NOT_FOUND.
	 */
	private Profile findCounterpart(Long userId, Long otherUserId) {
		Profile profile = profileService.findAllProfileById(List.of(otherUserId)).get(otherUserId);
		if (profile == null || profile.getUser().isSuspended() || blockService.isBlockedBetween(userId, otherUserId)) {
			throw new CustomException(MessageErrorCode.USER_NOT_FOUND);
		}
		return profile;
	}

	private MessageFindAllResponse.Counterpart toCounterpart(Long userId, Profile profile) {
		return new MessageFindAllResponse.Counterpart(
				userId,
				profile == null ? null : profile.getNickname(),
				profile == null ? null : profileService.profileImageUrl(profile));
	}

	private MessageFindAllResponse.MessageItem toItem(Long viewerId, Message message) {
		return new MessageFindAllResponse.MessageItem(
				message.getId(),
				message.isSentBy(viewerId),
				message.getContent(),
				message.isRead(),
				message.getCreatedAt());
	}

}
