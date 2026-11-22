package com.deary.server.domain.correction.dto.response;

import com.deary.server.domain.correction.entity.CorrectionReactionType;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public record CorrectionFindAllResponse(
		List<Activity> corrections,
		Long nextCursor
) {

	public record Activity(
			Long correctionId,
			Long diaryId,
			LocalDate diaryDate,
			@Schema(description = "기록 작성자 닉네임")
			String authorNickname,
			@Schema(description = "작성자가 공개 범위를 바꿔서 더 볼 수 없는 기록인지. true면 자물쇠를 보여 주고, 누르면 상세 대신 \"작성자가 공개 범위를 바꿔서 볼 수 없어요\" 안내. 이때 excerpt·comment는 null")
			boolean locked,
			@Schema(description = "기록 본문 앞부분. locked면 null")
			String excerpt,
			@Schema(description = "내가 남긴 코멘트. locked면 null")
			String comment,
			Instant correctedAt,
			@Schema(description = "이 교정에 받은 반응 종류 (예: THANKS)")
			List<CorrectionReactionType> reactions,
			@Schema(description = "아직 확인하지 않은 반응이 있는지")
			boolean hasUnreadReaction
	) {
	}

}
