package com.deary.server.domain.correction.service;

import java.util.List;

/**
 * 검증을 마친 AI 교정 결과. 모든 문장에 정확히 한 번씩 응답이 있다.
 */
public record AiCorrectionDraft(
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
