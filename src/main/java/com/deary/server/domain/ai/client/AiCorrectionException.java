package com.deary.server.domain.ai.client;

/**
 * AI 호출이 실패했거나 응답을 쓸 수 없을 때. 메시지에 일기 내용을 넣지 않는다.
 */
public class AiCorrectionException extends RuntimeException {

	public AiCorrectionException(String message) {
		super(message);
	}

	public AiCorrectionException(String message, Throwable cause) {
		super(message, cause);
	}

}
