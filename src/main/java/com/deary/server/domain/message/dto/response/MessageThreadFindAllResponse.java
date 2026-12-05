package com.deary.server.domain.message.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.List;

public record MessageThreadFindAllResponse(
		@Schema(description = "상대마다 봉투 하나. 마지막 쪽지가 최신인 상대가 먼저")
		List<Thread> threads,
		@Schema(description = "다음 요청의 cursor. null이면 마지막")
		Long nextCursor
) {

	public record Thread(
			MessageFindAllResponse.Counterpart counterpart,
			@Schema(description = "안 읽은 받은 쪽지 수. 1 이상이면 새 쪽지")
			long unreadCount,
			@Schema(description = "주고받은 쪽지 수")
			long messageCount,
			@Schema(description = "마지막 쪽지를 내가 보냈는지. 새 쪽지가 없고 true면 답장 기다리는 중")
			boolean lastSentByMe,
			@Schema(description = "마지막 쪽지를 주고받은 시각")
			Instant lastMessageAt
	) {
	}

}
