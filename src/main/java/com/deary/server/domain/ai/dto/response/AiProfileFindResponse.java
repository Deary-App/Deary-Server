package com.deary.server.domain.ai.dto.response;

import com.deary.server.domain.ai.entity.AiTone;
import io.swagger.v3.oas.annotations.media.Schema;

public record AiProfileFindResponse(
		@Schema(description = "AI 이름. 처음엔 Deary")
		String name,

		@Schema(description = "AI 사진 저장 경로. 기본 사진이면 null")
		String imagePath,

		@Schema(description = "AI 사진 보기 URL. 기본 사진이거나 Storage 설정이 없으면 null")
		String imageUrl,

		@Schema(description = "말투 (DEFAULT: 기본, KIND: 다정하게, FRIENDLY: 친구처럼, STRICT: 엄격하게, CUSTOM: 직접 입력). 처음엔 DEFAULT")
		AiTone tone,

		@Schema(description = "직접 입력한 말투. tone이 CUSTOM이 아니면 null")
		String customTone
) {
}
