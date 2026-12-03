package com.deary.server.domain.comment.exception;

import com.deary.server.global.exception.ErrorCode;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;

@Getter
@RequiredArgsConstructor
public enum DiaryCommentErrorCode implements ErrorCode {

	PRIVATE_DIARY(HttpStatus.BAD_REQUEST, "COMMENT_PRIVATE_DIARY", "나만 보기 기록에는 댓글을 달 수 없어요."),
	COMMENT_NOT_FOUND(HttpStatus.NOT_FOUND, "COMMENT_NOT_FOUND", "댓글을 찾을 수 없습니다."),
	REPLY_NOT_ALLOWED(HttpStatus.BAD_REQUEST, "COMMENT_REPLY_NOT_ALLOWED", "이 댓글에는 답글을 달 수 없어요."),
	NOT_REMOVABLE(HttpStatus.FORBIDDEN, "COMMENT_NOT_REMOVABLE", "내 댓글이나 내 기록에 달린 댓글만 지울 수 있어요.");

	private final HttpStatus status;
	private final String code;
	private final String message;

}
