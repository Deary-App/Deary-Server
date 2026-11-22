package com.deary.server.domain.ai.exception;

import com.deary.server.global.exception.ErrorCode;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;

@Getter
@RequiredArgsConstructor
public enum AiErrorCode implements ErrorCode {

	INVALID_AI_PROFILE_IMAGE(HttpStatus.BAD_REQUEST, "AI_PROFILE_INVALID_IMAGE", "AI 프로필 사진을 다시 올려 주세요."),
	CUSTOM_TONE_REQUIRED(HttpStatus.BAD_REQUEST, "AI_PROFILE_CUSTOM_TONE_REQUIRED", "말투를 직접 입력해 주세요.");

	private final HttpStatus status;
	private final String code;
	private final String message;

}
