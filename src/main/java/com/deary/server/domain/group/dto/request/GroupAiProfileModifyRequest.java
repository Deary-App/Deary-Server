package com.deary.server.domain.group.dto.request;

import com.deary.server.domain.ai.entity.AiTone;
import com.deary.server.domain.ai.entity.AiWaitingTime;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record GroupAiProfileModifyRequest(
		@Schema(description = "그룹 AI 이름 (1~20자)", example = "Deary")
		@NotBlank(message = "AI 이름을 입력해 주세요.")
		@Size(max = 20, message = "AI 이름은 20자 이하로 입력해 주세요.")
		String name,

		@Schema(description = "그룹 AI 사진 경로. 그룹 AI 사진 업로드 URL 발급(POST /uploads/groups/{groupId}/ai-image)으로 받은 path이거나 이미 저장된 사진 경로. null이면 기본 사진")
		@Size(max = 255, message = "AI 사진 경로가 너무 깁니다.")
		String imagePath,

		@Schema(description = "말투 (DEFAULT: 기본, KIND: 다정하게, FRIENDLY: 친구처럼, STRICT: 엄격하게, CUSTOM: 직접 입력)")
		@NotNull(message = "말투를 선택해 주세요.")
		AiTone tone,

		@Schema(description = "직접 입력한 말투 (50자 이하). tone이 CUSTOM일 때만 필수")
		@Size(max = 50, message = "말투는 50자 이하로 입력해 주세요.")
		String customTone,

		@Schema(description = "그룹에 공개한 기록에 멤버 교정이 없을 때 그룹 AI가 교정하기까지 기다리는 시간 (HOURS_12, DAY_1, DAY_2)")
		@NotNull(message = "기다리는 시간을 선택해 주세요.")
		AiWaitingTime waitingTime
) {
}
