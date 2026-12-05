package com.deary.server.domain.group.dto.response;

import com.deary.server.domain.group.entity.GroupRole;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

public record GroupFindAllResponse(
		@Schema(description = "내 그룹. 들어간 순서")
		List<GroupSummary> groups
) {

	public record GroupSummary(
			Long groupId,
			String name,
			long memberCount,
			GroupRole myRole,
			@Schema(description = "이 그룹의 새 기록 알림(푸시)을 받는지")
			boolean diaryNotification
	) {
	}

}
