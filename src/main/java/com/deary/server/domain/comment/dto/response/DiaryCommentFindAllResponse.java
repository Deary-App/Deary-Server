package com.deary.server.domain.comment.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.List;

public record DiaryCommentFindAllResponse(
		@Schema(description = "원댓글. 오래된 것이 위. 답글은 각 원댓글의 replies에 있다")
		List<Comment> comments,
		@Schema(description = "다음 요청의 cursor(마지막 원댓글 ID). null이면 마지막")
		Long nextCursor
) {

	public record Comment(
			Long commentId,
			@Schema(description = "답글이면 원댓글 ID. 원댓글이면 null")
			Long parentId,
			@Schema(description = "삭제·숨김 등으로 내용 없이 자리만 남은 원댓글인지. true면 작성자 정보·본문이 비어 있다")
			boolean deleted,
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
			boolean removable,
			@Schema(description = "답글. 오래된 것이 위. 답글에서는 빈 목록")
			List<Comment> replies
	) {
	}

}
