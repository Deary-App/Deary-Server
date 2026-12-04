package com.deary.server.domain.message.dto.response;

import com.deary.server.domain.message.entity.MessageSendStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.List;

public record MessageFindAllResponse(
		Counterpart counterpart,
		@Schema(description = "지금 이 상대에게 보낼 수 있는지 (SENDABLE: 보낼 수 있음, NO_INTERACTION: 교류 없음, WAITING_REPLY: 답장 기다리는 중)")
		MessageSendStatus sendStatus,
		@Schema(description = "오늘(한국시간) 더 보낼 수 있는 쪽지 수. 모든 상대에게 보낸 쪽지를 합쳐 하루 3통")
		int remainingCount,
		@Schema(description = "이 상대와 주고받은 쪽지 수")
		long messageCount,
		@Schema(description = "쪽지. 최신이 먼저")
		List<MessageItem> messages,
		@Schema(description = "다음 요청의 cursor. null이면 마지막")
		Long nextCursor
) {

	public record Counterpart(
			Long userId,
			@Schema(description = "프로필이 없으면 null")
			String nickname,
			String profileImageUrl
	) {
	}

	public record MessageItem(
			Long messageId,
			@Schema(description = "내가 보낸 쪽지인지")
			boolean mine,
			String content,
			@Schema(description = "받은 사람이 읽었는지")
			boolean read,
			Instant createdAt
	) {
	}

}
