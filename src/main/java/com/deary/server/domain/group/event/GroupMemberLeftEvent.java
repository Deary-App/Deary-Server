package com.deary.server.domain.group.event;

/**
 * 멤버가 그룹을 나갔거나 내보내졌다. 그 사람이 이 그룹에 공개한 기록에서 그룹 공개를 빼고,
 * 그 사람이 맡고 있던 교정 중 더 볼 수 없는 것을 푼다. 같은 트랜잭션에서 처리한다.
 */
public record GroupMemberLeftEvent(
		Long groupId,
		Long userId
) {
}
