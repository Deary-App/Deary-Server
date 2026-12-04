package com.deary.server.domain.group.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;

public record GroupInviteFindResponse(
		Long groupId,
		@Schema(description = "그룹 이름. \"'우리 스터디'에 들어갈까요?\"에 쓴다")
		String name,
		long memberCount
) {
}
