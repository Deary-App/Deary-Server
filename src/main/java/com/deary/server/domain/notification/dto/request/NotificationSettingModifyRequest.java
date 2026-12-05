package com.deary.server.domain.notification.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

public record NotificationSettingModifyRequest(
		@Schema(description = "교정 도착·고마워요 푸시")
		@NotNull(message = "교정 알림 설정을 보내 주세요.")
		Boolean correction,

		@Schema(description = "내 기록에 댓글 푸시")
		@NotNull(message = "댓글 알림 설정을 보내 주세요.")
		Boolean comment,

		@Schema(description = "내 댓글에 답글 푸시")
		@NotNull(message = "답글 알림 설정을 보내 주세요.")
		Boolean commentReply,

		@Schema(description = "그룹 새 기록 푸시 전체. 꺼져 있으면 그룹마다 켜 두어도 보내지 않는다")
		@NotNull(message = "그룹 새 기록 알림 설정을 보내 주세요.")
		Boolean groupDiary,

		@Schema(description = "쪽지 도착 푸시")
		@NotNull(message = "쪽지 알림 설정을 보내 주세요.")
		Boolean message
) {
}
