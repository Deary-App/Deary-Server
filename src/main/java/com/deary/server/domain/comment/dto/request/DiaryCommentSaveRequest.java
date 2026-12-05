package com.deary.server.domain.comment.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record DiaryCommentSaveRequest(
		@Schema(description = "댓글 (200자 이하)")
		@NotBlank(message = "댓글을 입력해 주세요.")
		@Size(max = 200, message = "댓글은 200자 이내로 입력해 주세요.")
		String content,
		@Schema(description = "답글이면 원댓글 ID. 답글에는 답글을 달 수 없다. 없으면 원댓글")
		Long parentId
) {
}
