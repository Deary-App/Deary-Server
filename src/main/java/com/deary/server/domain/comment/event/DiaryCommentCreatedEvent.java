package com.deary.server.domain.comment.event;

/**
 * 댓글이 저장됐다. 기록 작성자에게 댓글 알림, 답글이면 원댓글 작성자에게 답글 알림을 보내고(자기 댓글 제외), AI 자동 검수가 댓글을 검사한다.
 *
 * @param parentCommentId 답글이면 원댓글 ID, 원댓글이면 null
 * @param parentAuthorId 답글이면 원댓글 작성자 ID. 원댓글이거나, 원댓글 작성자가 이제 이 기록을 볼 수 없으면(그룹을 나감, 기록 작성자와 차단, 기록 신고) null
 * @param content 댓글 내용. 댓글·답글 푸시 본문에 쓴다
 */
public record DiaryCommentCreatedEvent(
		Long commentId,
		Long diaryId,
		Long diaryAuthorId,
		Long commenterId,
		Long parentCommentId,
		Long parentAuthorId,
		String content
) {
}
