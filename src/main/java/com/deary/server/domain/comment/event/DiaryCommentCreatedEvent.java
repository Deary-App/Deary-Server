package com.deary.server.domain.comment.event;

/**
 * 댓글이 저장됐다. 기록 작성자에게 댓글 알림을 보내고(자기 댓글 제외), AI 자동 검수가 댓글을 검사한다.
 */
public record DiaryCommentCreatedEvent(
		Long commentId,
		Long diaryId,
		Long diaryAuthorId,
		Long commenterId
) {
}
