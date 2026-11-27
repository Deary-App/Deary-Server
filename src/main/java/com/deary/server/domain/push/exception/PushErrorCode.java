package com.deary.server.domain.push.exception;

import com.deary.server.global.exception.ErrorCode;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;

@Getter
@RequiredArgsConstructor
public enum PushErrorCode implements ErrorCode {

	ADMIN_PUSH_TARGET_REQUIRED(HttpStatus.BAD_REQUEST, "PUSH_ADMIN_TARGET_REQUIRED", "받을 사용자 ID나 그룹 ID를 입력해 주세요."),
	ADMIN_PUSH_DUPLICATE_LANGUAGE(HttpStatus.BAD_REQUEST, "PUSH_ADMIN_DUPLICATE_LANGUAGE", "같은 언어의 문구가 두 번 들어 있습니다."),
	ADMIN_PUSH_ADVERTISING_NIGHT(HttpStatus.BAD_REQUEST, "PUSH_ADMIN_ADVERTISING_NIGHT", "광고성 알림은 한국 시간 오전 8시부터 오후 9시 사이에만 보낼 수 있습니다."),
	ADMIN_PUSH_UNAVAILABLE(HttpStatus.SERVICE_UNAVAILABLE, "PUSH_ADMIN_UNAVAILABLE", "지금은 푸시 알림을 보낼 수 없습니다. 푸시 설정을 확인해 주세요.");

	private final HttpStatus status;
	private final String code;
	private final String message;

}
