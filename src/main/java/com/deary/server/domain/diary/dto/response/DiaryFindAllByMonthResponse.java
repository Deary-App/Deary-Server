package com.deary.server.domain.diary.dto.response;

import com.deary.server.domain.correction.entity.CorrectionBadge;
import com.deary.server.domain.correction.entity.CorrectionProgress;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDate;
import java.util.List;

public record DiaryFindAllByMonthResponse(
		int year,
		int month,
		List<DiarySummary> diaries
) {

	public record DiarySummary(
			Long diaryId,
			LocalDate diaryDate,
			String title,
			@Schema(description = "공개 범위. true면 전체 공개, false면 나만 보기")
			boolean isPublic,
			String firstPhotoUrl,
			CorrectionProgress correctionProgress,
			CorrectionBadge correctionBadge
	) {
	}

}
