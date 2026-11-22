package com.deary.server.domain.ai.service;

import com.deary.server.domain.correction.service.CorrectionService;
import java.time.Duration;
import java.time.Instant;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * AI 교정을 꺼 둔 사람의 기록이 하루 동안 교정을 못 받으면 "교정이 아직 없어요" 알림으로 AI 교정을 안내한다.
 * 사람당 한 번이고, 처음으로 이런 일이 생겼을 때만 보낸다. 하루가 지난 뒤 하루 안에 쓴 기록만 보고,
 * 오래전에 쓴 기록으로 뒤늦게 알림을 보내지 않는다.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AiNudgeService {

	private static final Duration UNCORRECTED_FOR = Duration.ofDays(1);
	private static final Duration LOOKBACK = Duration.ofDays(1);

	private final CorrectionService correctionService;
	private final AiCorrectionSettingService aiCorrectionSettingService;

	public void sendAllNudge() {
		Instant until = Instant.now().minus(UNCORRECTED_FOR);
		correctionService.findAllUncorrectedDiaryIdByUserId(until.minus(LOOKBACK), until)
				.forEach((userId, diaryId) -> {
					try {
						if (aiCorrectionSettingService.handleNudge(userId, diaryId)) {
							log.info("AI 교정 안내 알림 userId={} diaryId={}", userId, diaryId);
						}
					} catch (RuntimeException exception) {
						log.warn("AI 교정 안내 알림 실패 userId={} error={}", userId, exception.getClass().getSimpleName());
					}
				});
	}

}
