package com.deary.server.domain.ai.service;

import java.util.concurrent.TimeUnit;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 1분마다 예약 시각이 지난 교정 요청을 AI가 교정한다. 여러 서버가 동시에 돌아도 맡기는 version 충돌로 한 번만 된다.
 */
@Component
@RequiredArgsConstructor
public class AiCorrectionScheduler {

	private final AiCorrectionService aiCorrectionService;

	@Scheduled(initialDelay = 1, fixedDelay = 1, timeUnit = TimeUnit.MINUTES)
	public void correctAllDue() {
		aiCorrectionService.correctAllDue();
	}

}
