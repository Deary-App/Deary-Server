package com.deary.server.domain.notification.dto.response;

import com.deary.server.domain.notification.entity.NotificationType;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.List;

public record NotificationFindAllResponse(
		@Schema(description = "알림. 최신 먼저. 서로 차단한 사람이 일으킨 알림과 숨겨진 댓글·쪽지의 알림은 빠진다. 쪽지 알림(MESSAGE)은 actor와의 쪽지를 연다")
		List<NotificationItem> notifications,
		@Schema(description = "다음 요청의 cursor. null이면 마지막")
		Long nextCursor
) {

	public record NotificationItem(
			Long notificationId,
			NotificationType type,
			@Schema(description = "알림을 일으킨 사람. AI 교정이거나 탈퇴 등으로 프로필이 없으면 null")
			Actor actor,
			@Schema(description = "AI 교정 알림의 AI 이름. 그 밖에는 null")
			String aiName,
			Long diaryId,
			@Schema(description = "댓글·답글 알림의 댓글 ID")
			Long commentId,
			@Schema(description = "그룹 새 기록 알림의 그룹 ID")
			Long groupId,
			@Schema(description = "운영자 공지·광고의 제목. 받은 기기 언어이며 광고면 (광고) 표시가 붙는다. 그 밖에는 null")
			String title,
			@Schema(description = "운영자 공지·광고의 본문. 광고면 수신 거부 방법이 붙는다. 그 밖에는 null")
			String body,
			@Schema(description = "운영자 공지·광고를 눌렀을 때 열 링크. 없으면 null")
			String link,
			boolean read,
			Instant createdAt
	) {
	}

	public record Actor(
			Long userId,
			String nickname,
			String profileImageUrl
	) {
	}

}
