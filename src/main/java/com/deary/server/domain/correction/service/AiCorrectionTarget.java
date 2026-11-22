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
		List<Sentence> sentences,
		// 그룹 하나에만 공개한 기록이면 그 그룹(그룹 AI가 교정). 아니면 null(작성자의 AI)
		Long groupId
) {

	public record Sentence(
			Long id,
			String content
	) {
	}

}
