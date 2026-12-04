package com.deary.server.domain.like.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;

public record DiaryLikeModifyResponse(
		@Schema(description = "내가 좋아요를 누른 상태인지")
		boolean likedByMe,
		@Schema(description = "좋아요 수(차단한 사람 것도 포함)")
		long likeCount
) {
}
