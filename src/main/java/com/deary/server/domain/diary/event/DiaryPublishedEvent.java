package com.deary.server.domain.diary.event;

/**
 * 나만 보기 기록을 전체 공개로 바꿨다. 나만 보기 기록은 자동 검수를 하지 않으므로, 공개할 때 AI 자동 검수가 검사한다.
 */
public record DiaryPublishedEvent(
		Long diaryId
) {
}
