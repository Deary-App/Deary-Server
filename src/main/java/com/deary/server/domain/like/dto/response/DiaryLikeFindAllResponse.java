package com.deary.server.domain.like.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.List;

public record DiaryLikeFindAllResponse(
		@Schema(description = "좋아요 누른 사람. 최근 먼저. 서로 차단한 사람은 빠진다")
		List<Liker> likers,
		@Schema(description = "다음 요청의 cursor. null이면 마지막")
		Long nextCursor
) {

	public record Liker(
			Long userId,
			String nickname,
			String profileImageUrl,
			Instant likedAt
	) {
	}

}
