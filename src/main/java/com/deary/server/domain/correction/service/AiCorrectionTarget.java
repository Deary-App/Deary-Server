package com.deary.server.domain.correction.service;

import java.util.List;

/**
 * AI가 맡은 교정 요청에서 교정에 필요한 내용만 꺼낸 것. 트랜잭션 밖에서 AI를 호출할 때 쓴다.
 */
public record AiCorrectionTarget(
		Long requestId,
		Long diaryId,
		Long authorId,
		String title,
		List<Sentence> sentences
) {

	public record Sentence(
			Long id,
			String content
	) {
	}

}
