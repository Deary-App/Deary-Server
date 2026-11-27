package com.deary.server.domain.ai.client;

/**
 * AI 호출이 실패했거나 응답을 쓸 수 없을 때. 메시지에 일기 내용을 넣지 않는다.
 * 공급자가 응답을 돌려준 뒤의 실패(형식 오류·끝나지 않은 응답 등)는 비용이 나가므로 호출 수에 센다.
 */
public class AiCorrectionException extends RuntimeException {

	private final boolean responseReceived;

	public AiCorrectionException(String message) {
		this(message, null, true);
	}

	public AiCorrectionException(String message, Throwable cause) {
		this(message, cause, true);
	}

	private AiCorrectionException(String message, Throwable cause, boolean responseReceived) {
		super(message, cause);
		this.responseReceived = responseReceived;
	}

	/**
	 * 공급자의 응답을 받기 전에 실패했다(설정 없음, 요청을 만들지 못함, 연결·HTTP 오류).
	 */
	public static AiCorrectionException beforeResponse(String message, Throwable cause) {
		return new AiCorrectionException(message, cause, false);
	}

	public boolean isResponseReceived() {
		return responseReceived;
	}

}
