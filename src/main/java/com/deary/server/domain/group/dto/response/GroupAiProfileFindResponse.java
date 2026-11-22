package com.deary.server.domain.group.dto.response;

import com.deary.server.domain.ai.entity.AiTone;
import com.deary.server.domain.ai.entity.AiWaitingTime;
import io.swagger.v3.oas.annotations.media.Schema;

public record GroupAiProfileFindResponse(
		@Schema(description = "그룹 AI 이름. 처음엔 Deary")
		String name,
		@Schema(description = "그룹 AI 사진 경로. 기본 사진이면 null")
		String imagePath,
		@Schema(description = "그룹 AI 사진 URL. 기본 사진이면 null")
		String imageUrl,
		AiTone tone,
		String customTone,
		@Schema(description = "그룹 AI가 교정하기까지 기다리는 시간. 처음엔 DAY_1")
		AiWaitingTime waitingTime,
		@Schema(description = "내가 바꿀 수 있는지(그룹장만). false면 \"그룹장만 바꿀 수 있어요\"")
		boolean editable
) {
}
