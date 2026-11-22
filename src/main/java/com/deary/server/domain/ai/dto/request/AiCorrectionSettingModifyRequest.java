package com.deary.server.domain.ai.dto.request;

import com.deary.server.domain.ai.entity.AiWaitingTime;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

public record AiCorrectionSettingModifyRequest(
		@Schema(description = "AI 교정을 켤지. 바꾸면 AI 교정 약관(AI_CORRECTION) 동의·철회로 기록된다")
		@NotNull(message = "AI 교정을 켤지 선택해 주세요.")
		Boolean enabled,

		@Schema(description = "전체 공개 기록에 사람 교정이 없을 때 AI가 교정하기까지 기다리는 시간 (HOURS_12: 12시간, DAY_1: 1일, DAY_2: 2일)")
		@NotNull(message = "기다리는 시간을 선택해 주세요.")
		AiWaitingTime waitingTime
) {
}
