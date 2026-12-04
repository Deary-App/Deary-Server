package com.deary.server.domain.report.service;

import com.deary.server.domain.ai.event.AiProfileChangedEvent;
import com.deary.server.domain.comment.event.DiaryCommentCreatedEvent;
import com.deary.server.domain.correction.event.CorrectionCompletedEvent;
import com.deary.server.domain.diary.event.DiaryCreatedEvent;
import com.deary.server.domain.diary.event.DiaryPublishedEvent;
import com.deary.server.domain.group.event.GroupProfileChangedEvent;
import com.deary.server.domain.profile.event.ProfileBioChangedEvent;
import com.deary.server.domain.profile.event.ProfileImageChangedEvent;
import com.deary.server.domain.profile.event.ProfileNicknameChangedEvent;
import com.deary.server.domain.report.entity.ReportTargetType;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * 일기·교정·댓글·프로필 사진·닉네임·그룹(이름·그룹 AI)·내 AI가 저장된 뒤 따로 자동 검수를 돌린다. 검사가 느리거나 실패해도 원래 요청에는 영향이 없다.
 */
@Component
@RequiredArgsConstructor
public class AutoModerationListener {

	private final AutoModerationService autoModerationService;

	@Async
	@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
	public void moderateDiary(DiaryCreatedEvent event) {
		autoModerationService.moderate(ReportTargetType.DIARY, event.diaryId());
	}

	@Async
	@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
	public void moderateComment(DiaryCommentCreatedEvent event) {
		autoModerationService.moderate(ReportTargetType.COMMENT, event.commentId());
	}

	@Async
	@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
	public void moderateGroup(GroupProfileChangedEvent event) {
		autoModerationService.moderateGroup(event.groupId());
	}

	@Async
	@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
	public void moderateAiProfile(AiProfileChangedEvent event) {
		autoModerationService.moderateAiProfile(event.userId());
	}

	@Async
	@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
	public void moderatePublishedDiary(DiaryPublishedEvent event) {
		autoModerationService.moderate(ReportTargetType.DIARY, event.diaryId());
	}

	@Async
	@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
	public void moderateCorrection(CorrectionCompletedEvent event) {
		// AI 교정은 신고·숨김 대상이 아니라 검사하지 않는다.
		if (event.isAi()) {
			return;
		}
		autoModerationService.moderate(ReportTargetType.CORRECTION, event.correctionId());
	}

	@Async
	@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
	public void moderateProfileImage(ProfileImageChangedEvent event) {
		autoModerationService.moderate(ReportTargetType.USER, event.userId());
	}

	@Async
	@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
	public void moderateNickname(ProfileNicknameChangedEvent event) {
		autoModerationService.moderateNickname(event.userId());
	}

	/**
	 * 자기소개는 댓글처럼 걸리면 바로 숨기고 신고함 "AI 자동 숨김"에 올린다.
	 */
	@Async
	@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
	public void moderateBio(ProfileBioChangedEvent event) {
		autoModerationService.moderate(ReportTargetType.BIO, event.userId());
	}

}
