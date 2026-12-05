package com.deary.server.domain.report.client;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * @param enabled OpenAI 검수에 걸린 글을 AI가 서비스 기준으로 한 번 더 판단할지. 끄면 걸린 대로 처리한다
 * @param model 재판단 모델. 비우면 AI 교정 모델을 쓴다. 공급자와 키는 AI 교정 설정(ai.correction)을 쓴다
 */
@ConfigurationProperties(prefix = "moderation.review")
public record ModerationReviewProperties(
		boolean enabled,
		String model
) {
}
