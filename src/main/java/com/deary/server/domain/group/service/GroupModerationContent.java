package com.deary.server.domain.group.service;

/**
 * 그룹 자동 검수 대상. text는 그룹 이름·그룹 AI 이름·직접 입력 말투, imageUrl은 그룹 AI 사진(없으면 null).
 */
public record GroupModerationContent(
		String text,
		String imageUrl
) {
}
