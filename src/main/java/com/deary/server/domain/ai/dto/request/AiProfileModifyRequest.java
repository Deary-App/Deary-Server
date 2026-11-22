package com.deary.server.domain.ai.dto.request;

import com.deary.server.domain.ai.entity.AiTone;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record AiProfileModifyRequest(
		@Schema(description = "AI 이름 (1~20자)", example = "Deary")
		@NotBlank(message = "AI 이름을 입력해 주세요.")
		@Size(max = 20, message = "AI 이름은 20자 이하로 입력해 주세요.")
		String name,

		@Schema(description = "AI 사진 저장 경로. 프로필 사진 업로드 URL 발급(POST /uploads/profile-image)으로 받은 path. null이면 기본 사진")
		@Size(max = 255, message = "AI 사진 경로가 너무 깁니다.")
		String imagePath,

		@Schema(description = "말투 (DEFAULT: 기본, KIND: 다정하게, FRIENDLY: 친구처럼, STRICT: 엄격하게, CUSTOM: 직접 입력)")
		@NotNull(message = "말투를 선택해 주세요.")
		AiTone tone,

		@Schema(description = "직접 입력한 말투 (50자 이하). tone이 CUSTOM일 때만 필수이고, 그 외에는 무시한다", example = "츤데레 아이돌처럼")
		@Size(max = 50, message = "말투는 50자 이하로 입력해 주세요.")
		String customTone
) {
}
