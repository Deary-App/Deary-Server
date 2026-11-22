package com.deary.server.domain.ai.event;

/**
 * 내 AI 프로필(이름·사진·말투)이 저장됐다. AI 교정 결과로 다른 사람에게도 보이므로 커밋된 뒤 자동 검수를 한다.
 */
public record AiProfileChangedEvent(
		Long userId
) {
}
