package com.deary.server.domain.diary.dto.response;

import com.deary.server.domain.correction.dto.response.PublicCorrectionResponse;
import com.deary.server.domain.correction.entity.CorrectionProgress;
import com.deary.server.domain.profile.entity.Language;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDate;
import java.util.List;

public record PublicDiaryFindResponse(
		Long diaryId,
		LocalDate diaryDate,
		String title,
		String content,
		Language language,
		List<DiaryPhotoResponse> photos,
		DiaryAuthorResponse author,
		CorrectionProgress correctionProgress,
		boolean mine,
		boolean correctable,
		boolean correctedByMe,
		PublicCorrectionResponse correction,
		@Schema(description = "좋아요 수(차단한 사람 것도 포함)")
		long likeCount,
		@Schema(description = "내가 좋아요를 눌렀는지")
		boolean likedByMe,
		@Schema(description = "댓글 수(숨김·정지된 사람의 댓글 제외)")
		long commentCount
) {
}
