package com.deary.server.domain.group.event;

/**
 * 그룹 이름이나 그룹 AI(이름·사진·말투)가 저장됐다. 멤버 모두에게 보이므로 커밋된 뒤 자동 검수를 한다.
 */
public record GroupProfileChangedEvent(
		Long groupId
) {
}
