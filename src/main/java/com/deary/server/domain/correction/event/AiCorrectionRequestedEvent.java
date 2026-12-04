package com.deary.server.domain.correction.event;

/**
 * AI가 맡은 교정 요청을 바로 처리해 달라는 요청(AI에게 바로 받기 등). 커밋된 뒤 따로 AI를 호출한다.
 */
public record AiCorrectionRequestedEvent(
		Long requestId
) {
}
