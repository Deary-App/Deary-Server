package com.deary.server.domain.push.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Size;

public record AdminPushExclusionSaveRequest(
		@Schema(description = "제외한 이유 메모(선택)", example = "운영팀 테스트 계정")
		@Size(max = 200, message = "메모는 200자 이하로 입력해 주세요.")
		String memo
) {
}
