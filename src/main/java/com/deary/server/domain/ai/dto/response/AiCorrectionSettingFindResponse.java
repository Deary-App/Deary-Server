package com.deary.server.domain.ai.dto.response;

import com.deary.server.domain.ai.entity.AiWaitingTime;
import io.swagger.v3.oas.annotations.media.Schema;

public record AiCorrectionSettingFindResponse(
		@Schema(description = "AI 교정이 켜져 있는지. AI 교정 약관(AI_CORRECTION)의 최신 동의 여부와 같다. 처음엔 false")
		boolean enabled,

		@Schema(description = "전체 공개 기록에 사람 교정이 없을 때 AI가 교정하기까지 기다리는 시간 (HOURS_12: 12시간, DAY_1: 1일, DAY_2: 2일). 처음엔 DAY_1")
		AiWaitingTime waitingTime
) {
}
