package com.deary.server.domain.profile.event;

/**
 * 자기소개가 새로 정해졌다. AI 자동 검수가 자기소개를 검사한다.
 */
public record ProfileBioChangedEvent(
		Long userId
) {
}
