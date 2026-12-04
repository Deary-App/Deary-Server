package com.deary.server.domain.ai.service;

import com.deary.server.domain.correction.event.AiCorrectionRequestedEvent;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * AI에게 바로 받기 요청이 커밋되면 스케줄러를 기다리지 않고 따로 AI 교정을 돌린다.
 */
@Component
@RequiredArgsConstructor
public class AiCorrectionRequestListener {

	private final AiCorrectionService aiCorrectionService;

	@Async
	@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
	public void correctRequested(AiCorrectionRequestedEvent event) {
		aiCorrectionService.correctRequested(event.requestId());
	}

}
