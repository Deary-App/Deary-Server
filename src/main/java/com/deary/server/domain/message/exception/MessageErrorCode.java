package com.deary.server.domain.message.exception;

import com.deary.server.global.exception.ErrorCode;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;

@Getter
@RequiredArgsConstructor
public enum MessageErrorCode implements ErrorCode {

	SELF_MESSAGE(HttpStatus.BAD_REQUEST, "MESSAGE_SELF", "나에게는 쪽지를 보낼 수 없어요."),
	USER_NOT_FOUND(HttpStatus.NOT_FOUND, "MESSAGE_USER_NOT_FOUND", "쪽지를 주고받을 사용자를 찾을 수 없습니다."),
	NO_INTERACTION(HttpStatus.FORBIDDEN, "MESSAGE_NO_INTERACTION", "교류가 있는 사람에게만 쪽지를 보낼 수 있어요."),
	WAITING_REPLY(HttpStatus.BAD_REQUEST, "MESSAGE_WAITING_REPLY", "답장이 오면 더 보낼 수 있어요."),
	DAILY_LIMIT_EXCEEDED(HttpStatus.BAD_REQUEST, "MESSAGE_DAILY_LIMIT_EXCEEDED", "쪽지는 하루에 3통까지 보낼 수 있어요.");

	private final HttpStatus status;
	private final String code;
	private final String message;

}
