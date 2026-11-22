package com.deary.server.domain.correction.event;

/**
 * 교정이 저장됐다. 일기 작성자에게 교정 도착 알림을 보내고, 사람 교정이면 AI 자동 검수가 교정 내용을 검사한다.
 *
 * @param correctorId 사람 교정자. AI 교정이면 null
 * @param aiName AI 교정일 때 알림에 쓸 AI 이름. 사람 교정이면 null
 */
public record CorrectionCompletedEvent(
		Long correctionId,
		Long diaryId,
		Long authorId,
		Long correctorId,
		String aiName
) {

	public static CorrectionCompletedEvent byHuman(Long correctionId, Long diaryId, Long authorId, Long correctorId) {
		return new CorrectionCompletedEvent(correctionId, diaryId, authorId, correctorId, null);
	}

	public static CorrectionCompletedEvent byAi(Long correctionId, Long diaryId, Long authorId, String aiName) {
		return new CorrectionCompletedEvent(correctionId, diaryId, authorId, null, aiName);
	}

	public boolean isAi() {
		return correctorId == null;
	}

}
