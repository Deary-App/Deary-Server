package com.deary.server.domain.correction.service;

import java.util.List;

/**
 * 검증을 마친 AI 교정 결과. 모든 문장에 정확히 한 번씩 응답이 있다. 사람 교정 결과 화면처럼 고친 문장과 코멘트만 있고 고친 이유는 없다.
 */
public record AiCorrectionDraft(
		String comment,
		List<Item> items
) {

	public record Item(
			Long sentenceId,
			boolean changed,
			String correctedContent
	) {
	}

}
