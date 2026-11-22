package com.deary.server.domain.correction.event;

/**
 * 다시 시도해도 AI 교정이 안 됐다. 푸시를 받을 수 있는 작성자에게 실패 알림을 보낸다.
 */
public record AiCorrectionFailedEvent(
		Long diaryId,
		Long authorId
) {
}
