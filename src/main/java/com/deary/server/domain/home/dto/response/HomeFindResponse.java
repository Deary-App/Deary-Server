package com.deary.server.domain.home.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;

public record HomeFindResponse(
		String nickname,
		String profileImageUrl,
		boolean hasUnreadCorrection,
		boolean hasUnreadCorrectionReaction,
		@Schema(description = "푸시로 알리지 못한 AI 교정 실패 기록 ID. 있으면 앱을 열 때 한 번 \"AI 교정이 실패했어요\" 팝업을 띄우고, 확인 API를 호출한다. 없으면 null")
		Long aiCorrectionFailedDiaryId
) {
}
