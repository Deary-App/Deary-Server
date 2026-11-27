package com.deary.server.domain.push.dto.response;

import java.util.List;

/**
 * 최근 운영자 푸시 기록(최신순).
 */
public record AdminPushFindAllResponse(
		List<AdminPushFindResponse> notifications
) {
}
