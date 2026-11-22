package com.deary.server.domain.diary.service;

import com.deary.server.domain.group.event.GroupDeletedEvent;
import com.deary.server.domain.group.event.GroupMemberLeftEvent;
import lombok.RequiredArgsConstructor;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * 그룹 나가기·내보내기·삭제를 같은 트랜잭션에서 기록 공개 범위에 반영한다.
 */
@Component
@RequiredArgsConstructor
public class DiaryGroupListener {

	private final DiaryService diaryService;

	@EventListener
	public void handleMemberLeft(GroupMemberLeftEvent event) {
		diaryService.handleGroupMemberLeft(event.groupId(), event.userId());
	}

	@EventListener
	public void handleGroupDeleted(GroupDeletedEvent event) {
		diaryService.handleGroupDeleted(event.groupId(), event.memberUserIds());
	}

}
