package com.deary.server.domain.diary.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;

public record DiaryAudienceModifyRequest(
		@Schema(description = "전체 공개 여부. false이면서 groupIds가 비어 있으면 나만 보기")
		@NotNull(message = "공개 범위를 선택해 주세요.")
		Boolean isPublic,

		@Schema(description = "공개할 그룹 ID(내가 멤버인 그룹). 비우면 그룹 공개 없음")
		@Size(max = 10, message = "그룹은 10개까지 고를 수 있어요.")
		List<@NotNull Long> groupIds
) {

	public List<Long> groupIdsOrEmpty() {
		return groupIds == null ? List.of() : groupIds;
	}

}
