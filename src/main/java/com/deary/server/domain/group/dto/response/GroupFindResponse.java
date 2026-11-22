package com.deary.server.domain.group.dto.response;

import com.deary.server.domain.group.entity.GroupRole;
import io.swagger.v3.oas.annotations.media.Schema;

public record GroupFindResponse(
		Long groupId,
		String name,
		@Schema(description = "멤버 수(그룹장 포함)")
		long memberCount,
		@Schema(description = "내 역할 (OWNER: 그룹장, MEMBER: 멤버)")
		GroupRole myRole,
		@Schema(description = "그룹 코드(8자리). 친구 초대에 쓰고, 그룹장이 다시 만들면 바뀐다")
		String inviteCode,
		@Schema(description = "초대 링크(앱 딥링크로 열린다)", example = "https://deary.app/g/8K2Q7XMP")
		String inviteUrl
) {
}
