package com.deary.server.domain.ai.client;

import com.deary.server.domain.ai.entity.AiTone;
import com.deary.server.domain.profile.entity.Language;
import com.deary.server.domain.profile.entity.LearningLevel;
import java.util.List;

/**
 * AI에게 보내는 교정 요청. 이메일 같은 계정 정보는 넣지 않는다.
 */
public record AiCorrectionInput(
		String title,
		List<Sentence> sentences,
		Language diaryLanguage,
		Language nativeLanguage,
		LearningLevel learningLevel,
		String aiName,
		AiTone tone,
		String customTone
) {

	public record Sentence(
			Long id,
			String content
	) {
	}

}
