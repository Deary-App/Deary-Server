package com.deary.server.domain.group.dto.response;

import com.deary.server.domain.group.entity.GroupRole;
import com.deary.server.domain.profile.entity.Language;
import com.deary.server.domain.profile.entity.LearningLevel;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

public record GroupMemberFindAllResponse(
		@Schema(description = "멤버. 그룹장 먼저, 그다음 들어온 순서")
		List<Member> members
) {

	public record Member(
			Long userId,
			String nickname,
			String profileImageUrl,
			Language nativeLanguage,
			Language learningLanguage,
			LearningLevel learningLevel,
			GroupRole role
	) {
	}

}
