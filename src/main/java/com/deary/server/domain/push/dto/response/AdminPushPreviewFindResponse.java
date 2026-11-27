package com.deary.server.domain.push.dto.response;

import com.deary.server.domain.push.entity.PushLanguage;
import java.util.List;

/**
 * 보내기 전에 확인하는 대상 수와 실제로 보낼 문구((광고)·수신 거부 안내를 붙인 뒤).
 */
public record AdminPushPreviewFindResponse(
		int recipientCount,
		int deviceCount,
		List<LanguagePreview> languages
) {

	public record LanguagePreview(
			PushLanguage language,
			int deviceCount,
			String title,
			String body
	) {
	}

}
