package com.deary.server.domain.ai.client;

import java.util.List;

/**
 * AI 교정 결과. 모국어로 쓴 기록이면 모든 문장을 바꾸지 않고 코멘트만 남긴다.
 */
public record AiCorrectionResult(
		boolean writtenInNativeLanguage,
		String comment,
		List<Item> items
) {

	public record Item(
			Long sentenceId,
			boolean changed,
			String correctedContent,
			String reason
	) {
	}

}
