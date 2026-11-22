package com.deary.server.domain.ai.service;

import java.util.concurrent.TimeUnit;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 10분마다 "교정이 아직 없어요" 알림 대상을 찾는다.
 */
@Component
@RequiredArgsConstructor
public class AiNudgeScheduler {

	private final AiNudgeService aiNudgeService;

	@Scheduled(initialDelay = 5, fixedDelay = 10, timeUnit = TimeUnit.MINUTES)
	public void sendAllNudge() {
		aiNudgeService.sendAllNudge();
	}

}
