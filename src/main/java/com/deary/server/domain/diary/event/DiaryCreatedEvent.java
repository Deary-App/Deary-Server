package com.deary.server.domain.diary.event;

/**
 * 공개 범위가 있는 일기가 저장됐다. AI 자동 검수가 글과 사진을 검사하고, 그룹에 공개했으면 그룹 멤버에게 새 기록 알림을 보낸다.
 */
public record DiaryCreatedEvent(
		Long diaryId,
		Long authorId
) {
}
