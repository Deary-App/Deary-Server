package com.deary.server.domain.diary.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

public record PublicDiaryFindAllByMonthResponse(
		int year,
		int month,
		@Schema(description = "그 달의 공개 기록. 날짜순(이전기록탭과 같은 순서)")
		List<PublicDiaryFindAllResponse.PublicDiaryCard> diaries
) {
}
