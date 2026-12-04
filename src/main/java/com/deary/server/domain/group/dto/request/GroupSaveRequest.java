package com.deary.server.domain.group.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record GroupSaveRequest(
		@Schema(description = "그룹 이름 (2~20자)", example = "우리 스터디")
		@NotBlank(message = "그룹 이름을 입력해 주세요.")
		@Size(max = 20, message = "그룹 이름은 2~20자로 입력해 주세요.")
		String name
) {
}
