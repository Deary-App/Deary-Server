package com.deary.server.domain.group.event;

import java.util.List;

/**
 * 그룹이 삭제됐다. 이 그룹에 공개한 기록에서 그룹 공개를 뺀다. 같은 트랜잭션에서 처리한다.
 */
public record GroupDeletedEvent(
		Long groupId,
		List<Long> memberUserIds
) {
}
