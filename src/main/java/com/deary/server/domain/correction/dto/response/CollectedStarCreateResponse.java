package com.deary.server.domain.correction.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;

public record CollectedStarCreateResponse(
		@Schema(description = "이번 요청으로 별을 옮겼는지. 옮길 별이 없었으면 false")
		boolean collected,
		@Schema(description = "옮긴 뒤 남은, 아직 보관함에 옮기지 않은 별 수")
		long uncollectedStarCount,
		@Schema(description = "옮긴 뒤 보관함에 옮긴 별 수(상자 안 별)")
		long collectedStarCount,
		@Schema(description = "교정한 일기 수(별 옮김 여부와 상관없이 전체). 별을 옮겨도 바뀌지 않는다")
		long correctedDiaryCount
) {
}
