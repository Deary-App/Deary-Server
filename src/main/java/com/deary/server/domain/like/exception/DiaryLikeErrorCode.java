package com.deary.server.domain.like.exception;

import com.deary.server.global.exception.ErrorCode;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;

@Getter
@RequiredArgsConstructor
public enum DiaryLikeErrorCode implements ErrorCode {

	PRIVATE_DIARY(HttpStatus.BAD_REQUEST, "LIKE_PRIVATE_DIARY", "나만 보기 기록에는 좋아요를 누를 수 없어요."),
	AUTHOR_ONLY(HttpStatus.FORBIDDEN, "LIKE_AUTHOR_ONLY", "좋아요 누른 사람은 작성자만 볼 수 있어요.");

	private final HttpStatus status;
	private final String code;
	private final String message;

}
