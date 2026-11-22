package com.deary.server.domain.diary.dto.response;

import com.deary.server.domain.correction.entity.CorrectionBadge;
import com.deary.server.domain.correction.entity.CorrectionProgress;
import com.deary.server.domain.profile.entity.Language;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDate;
import java.util.List;

public record DiaryFindResponse(
		Long diaryId,
		LocalDate diaryDate,
		String title,
		String content,
		Language language,
		@Schema(description = "전체 공개 여부. false이면서 groupIds가 비어 있으면 나만 보기")
		boolean isPublic,
		@Schema(description = "공개한 그룹 ID")
		List<Long> groupIds,
		List<DiaryPhotoResponse> photos,
		CorrectionProgress correctionProgress,
		CorrectionBadge correctionBadge,
		@Schema(description = "AI 교정이 실패해 사람 교정을 기다리는 중인지. true면 실패 안내와 다시 받기 버튼을 보여 준다")
		boolean aiCorrectionFailed,
		@Schema(description = "AI가 지금 교정하고 있는지. true면 \"AI가 교정하고 있어요\"를 보여 준다")
		boolean aiCorrecting,
		@Schema(description = "좋아요 수(차단한 사람 것도 포함). 나만 보기면 0")
		long likeCount,
		@Schema(description = "댓글 수(숨김·정지된 사람의 댓글 제외). 나만 보기면 0")
		long commentCount
) {
}
