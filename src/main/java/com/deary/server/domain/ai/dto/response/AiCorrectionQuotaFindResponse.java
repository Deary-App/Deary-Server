package com.deary.server.domain.ai.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;

public record AiCorrectionQuotaFindResponse(
		@Schema(description = "오늘 AI 교정 횟수(나만 보기 자동 교정 + AI에게 바로 받기)를 다 썼는지. 남은 횟수는 보여 주지 않는다")
		boolean limitReached
) {
}
