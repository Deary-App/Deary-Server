package com.deary.server.domain.ai.entity;

import java.time.Duration;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * 전체 공개 기록에 사람 교정이 없을 때 AI가 교정하기까지 기다리는 시간.
 */
@Getter
@RequiredArgsConstructor
public enum AiWaitingTime {

	HOURS_12(Duration.ofHours(12)),
	DAY_1(Duration.ofDays(1)),
	DAY_2(Duration.ofDays(2));

	public static final AiWaitingTime DEFAULT = DAY_1;

	private final Duration duration;

}
