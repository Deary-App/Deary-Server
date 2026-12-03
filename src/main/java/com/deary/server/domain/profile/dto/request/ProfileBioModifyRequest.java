package com.deary.server.domain.profile.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record ProfileBioModifyRequest(
		@Schema(description = "자기소개 한 줄(50자 이하). 비우거나 null이면 지운다", example = "일본어 공부 중인 대학생이에요")
		@Size(max = 50, message = "자기소개는 50자 이하여야 합니다.")
		@Pattern(regexp = "^[^\\r\\n]*$", message = "자기소개는 한 줄로 써 주세요.")
		String bio
) {
}
