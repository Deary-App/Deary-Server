package com.deary.server.domain.ai.event;

/**
 * AI 교정을 꺼 둔 사람의 기록이 하루 동안 교정을 못 받았다. "교정이 아직 없어요" 푸시를 보낸다.
 */
public record AiNudgeEvent(
		Long userId,
		Long diaryId
) {
}
