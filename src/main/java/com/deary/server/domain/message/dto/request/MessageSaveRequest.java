package com.deary.server.domain.message.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record MessageSaveRequest(
		@Schema(description = "쪽지 내용 (300자 이하, 글자만)")
		@NotBlank(message = "쪽지를 입력해 주세요.")
		@Size(max = 300, message = "쪽지는 300자 이내로 입력해 주세요.")
		String content
) {
}
