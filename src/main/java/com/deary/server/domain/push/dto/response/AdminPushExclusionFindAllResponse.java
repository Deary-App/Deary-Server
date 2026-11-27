package com.deary.server.domain.push.dto.response;

import java.time.Instant;
import java.util.List;

/**
 * 운영자 푸시 제외 목록(최근에 추가한 순).
 */
public record AdminPushExclusionFindAllResponse(
		List<Exclusion> exclusions
) {

	public record Exclusion(
			Long userId,
			String nickname,
			String memo,
			Instant createdAt
	) {
	}

}
