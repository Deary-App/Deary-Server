package com.deary.server.domain.diary.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

public record DiaryAudienceModifyRequest(
		@Schema(description = "true면 전체 공개, false면 나만 보기")
		@NotNull(message = "공개 범위를 선택해 주세요.")
		Boolean isPublic
) {
}
