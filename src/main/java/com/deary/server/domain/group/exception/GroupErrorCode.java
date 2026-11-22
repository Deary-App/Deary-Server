package com.deary.server.domain.group.exception;

import com.deary.server.global.exception.ErrorCode;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;

@Getter
@RequiredArgsConstructor
public enum GroupErrorCode implements ErrorCode {

	GROUP_NOT_FOUND(HttpStatus.NOT_FOUND, "GROUP_NOT_FOUND", "그룹을 찾을 수 없습니다."),
	NOT_OWNER(HttpStatus.FORBIDDEN, "GROUP_NOT_OWNER", "그룹장만 할 수 있어요."),
	INVALID_NAME(HttpStatus.BAD_REQUEST, "GROUP_INVALID_NAME", "그룹 이름은 2~20자로 입력해 주세요."),
	OWNER_CANNOT_LEAVE(HttpStatus.BAD_REQUEST, "GROUP_OWNER_CANNOT_LEAVE", "그룹장은 그룹을 나갈 수 없어요. 그룹을 삭제해 주세요."),
	CANNOT_REMOVE_OWNER(HttpStatus.BAD_REQUEST, "GROUP_CANNOT_REMOVE_OWNER", "그룹장은 내보낼 수 없어요."),
	MEMBER_NOT_FOUND(HttpStatus.NOT_FOUND, "GROUP_MEMBER_NOT_FOUND", "그룹 멤버를 찾을 수 없습니다."),
	INVITE_NOT_FOUND(HttpStatus.NOT_FOUND, "GROUP_INVITE_NOT_FOUND", "그룹 코드가 바뀌었거나 없는 코드예요."),
	BANNED(HttpStatus.FORBIDDEN, "GROUP_BANNED", "이 그룹에는 들어갈 수 없어요."),
	ALREADY_MEMBER(HttpStatus.CONFLICT, "GROUP_ALREADY_MEMBER", "이미 들어가 있는 그룹이에요."),
	GROUP_FULL(HttpStatus.CONFLICT, "GROUP_FULL", "그룹 인원이 다 찼어요."),
	GROUP_LIMIT_EXCEEDED(HttpStatus.CONFLICT, "GROUP_LIMIT_EXCEEDED", "그룹은 10개까지 들어갈 수 있어요."),
	TOO_MANY_INVITE_ATTEMPTS(HttpStatus.TOO_MANY_REQUESTS, "GROUP_TOO_MANY_INVITE_ATTEMPTS", "그룹 코드를 너무 많이 틀렸어요. 잠시 후 다시 시도해 주세요.");

	private final HttpStatus status;
	private final String code;
	private final String message;

}
