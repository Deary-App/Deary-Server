package com.deary.server.domain.correction.dto.response;

import com.deary.server.domain.correction.entity.CorrectionReactionType;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.List;

public record CorrectionFindResponse(
		Long correctionId,
		Long diaryId,
		Corrector corrector,
		String comment,
		Instant correctedAt,
		Instant readAt,
		List<Item> items,
		@Schema(description = "내가 이 교정에 보낸 반응 종류 (예: THANKS)")
		List<CorrectionReactionType> reactions
) {

	public record Corrector(
			@Schema(description = "교정한 회원 ID. AI 교정이면 null")
			Long userId,
			@Schema(description = "교정한 회원 닉네임. AI 교정이면 AI 교정 시점의 AI 이름(그룹 AI 교정이면 그룹 AI). 보는 사람과 관계없이 같고, 운영자가 숨긴 AI 이름이면 Deary")
			String nickname,
			@Schema(description = "프로필 사진 URL. AI 교정이면 AI 교정 시점의 AI 사진 URL(그룹 AI 교정이면 그룹 AI, 기본 사진이거나 운영자가 내린 사진이면 null)")
			String profileImageUrl,
			@Schema(description = "AI 교정인지. AI 교정에는 프로필 이동·신고·차단·고마워요가 없다")
			boolean ai
	) {
	}

	@Schema(name = "CorrectionResultItem")
	public record Item(
			Long sentenceId,
			int sentenceIndex,
			String original,
			boolean changed,
			String correctedContent,
			String reason
	) {
	}

}
