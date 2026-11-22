package com.deary.server.domain.comment.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.List;

public record DiaryCommentFindAllResponse(
		@Schema(description = "댓글. 오래된 것이 위")
		List<Comment> comments,
		@Schema(description = "다음 요청의 cursor. null이면 마지막")
		Long nextCursor
) {

	public record Comment(
			Long commentId,
			Long userId,
			String nickname,
			String profileImageUrl,
			String content,
			Instant createdAt,
			@Schema(description = "기록 작성자가 쓴 댓글인지. true면 \"작성자\" 표시")
			boolean byDiaryAuthor,
			@Schema(description = "내 댓글인지")
			boolean mine,
			@Schema(description = "내가 지울 수 있는지(내 댓글이거나 내 기록에 달린 댓글)")
			boolean removable
	) {
	}

}
