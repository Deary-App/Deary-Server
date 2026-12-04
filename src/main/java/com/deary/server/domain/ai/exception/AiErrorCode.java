package com.deary.server.domain.ai.exception;

import com.deary.server.global.exception.ErrorCode;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;

@Getter
@RequiredArgsConstructor
public enum AiErrorCode implements ErrorCode {

	INVALID_AI_PROFILE_IMAGE(HttpStatus.BAD_REQUEST, "AI_PROFILE_INVALID_IMAGE", "AI 프로필 사진을 다시 올려 주세요."),
	CUSTOM_TONE_REQUIRED(HttpStatus.BAD_REQUEST, "AI_PROFILE_CUSTOM_TONE_REQUIRED", "말투를 직접 입력해 주세요."),
	AI_CORRECTION_UNAVAILABLE(HttpStatus.SERVICE_UNAVAILABLE, "AI_CORRECTION_UNAVAILABLE", "지금은 AI 교정을 받을 수 없어요. 잠시 후 다시 시도해 주세요.");

	private final HttpStatus status;
	private final String code;
	private final String message;

}
