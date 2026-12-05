package com.deary.server.domain.group.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

public record GroupNotificationModifyRequest(
		@Schema(description = "이 그룹의 새 기록 알림(푸시)을 받는지")
		@NotNull(message = "알림을 받을지 선택해 주세요.")
		Boolean diaryNotification
) {
}
