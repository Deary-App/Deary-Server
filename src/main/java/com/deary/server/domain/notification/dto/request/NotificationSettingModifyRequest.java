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
		Boolean commentReply
) {
}
