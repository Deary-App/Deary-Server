package com.deary.server.domain.report.service;

import com.deary.server.domain.comment.entity.DiaryComment;
import com.deary.server.domain.comment.repository.DiaryCommentRepository;
import com.deary.server.domain.correction.entity.Correction;
import com.deary.server.domain.correction.repository.CorrectionRepository;
import com.deary.server.domain.diary.entity.Diary;
import com.deary.server.domain.diary.repository.DiaryRepository;
import com.deary.server.domain.diary.service.DiaryVisibilityService;
import com.deary.server.domain.group.service.GroupService;
import com.deary.server.domain.message.entity.Message;
import com.deary.server.domain.message.repository.MessageRepository;
import com.deary.server.domain.profile.entity.Profile;
import com.deary.server.domain.profile.service.ProfileService;
import com.deary.server.domain.report.dto.request.ReportSaveRequest;
import com.deary.server.domain.report.dto.response.ReportCreateResponse;
import com.deary.server.domain.report.entity.Report;
import com.deary.server.domain.report.entity.ReportTargetType;
import com.deary.server.domain.report.event.ReportRegisteredEvent;
import com.deary.server.domain.report.exception.ReportErrorCode;
import com.deary.server.domain.report.repository.ReportRepository;
import com.deary.server.domain.user.entity.User;
import com.deary.server.domain.user.service.UserService;
import com.deary.server.global.exception.CommonErrorCode;
import com.deary.server.global.exception.CustomException;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class ReportService {

	private final ReportRepository reportRepository;
	private final DiaryRepository diaryRepository;
	private final DiaryVisibilityService diaryVisibilityService;
	private final GroupService groupService;
	private final DiaryCommentRepository diaryCommentRepository;
	private final CorrectionRepository correctionRepository;
	private final MessageRepository messageRepository;
	private final UserService userService;
	private final ProfileService profileService;
	private final ApplicationEventPublisher eventPublisher;

	@Transactional
	public ReportCreateResponse registerReport(Long userId, ReportSaveRequest request) {
		User reporter = userService.findUser(userId);
		User targetUser = findTargetUser(userId, request.targetType(), request.targetId())
				.orElseThrow(() -> new CustomException(ReportErrorCode.TARGET_NOT_FOUND));
		if (targetUser.getId().equals(userId)) {
			throw new CustomException(ReportErrorCode.SELF_REPORT);
		}
		Optional<Report> existingReport = reportRepository.findReportByReporterIdAndTargetTypeAndTargetId(
				userId, request.targetType(), request.targetId());
		if (existingReport.isPresent()) {
			return new ReportCreateResponse(existingReport.get().getId());
		}
		Report report = Report.create(reporter, request.targetType(), request.targetId(), targetUser,
				request.reason(), blankToNull(request.detail()));
		try {
			reportRepository.saveAndFlush(report);
		} catch (DataIntegrityViolationException exception) {
			throw new CustomException(CommonErrorCode.CONFLICT);
		}
		eventPublisher.publishEvent(new ReportRegisteredEvent(report.getId(), report.getTargetType(),
				report.getTargetId(), report.getReason(), report.getSource(), report.getCreatedAt()));
		return new ReportCreateResponse(report.getId());
	}

	@Transactional(readOnly = true)
	public boolean hasReported(Long userId, ReportTargetType targetType, Long targetId) {
		return reportRepository.existsReportByReporterIdAndTargetTypeAndTargetId(userId, targetType, targetId);
	}

	// 볼 수 없는 기록(나만 보기 등)은 신고할 수 없다.
	private Optional<User> findTargetUser(Long reporterId, ReportTargetType targetType, Long targetId) {
		return switch (targetType) {
			case DIARY -> diaryRepository.findById(targetId)
					.filter(diary -> diaryVisibilityService.isVisible(reporterId, diary))
					.map(Diary::getUser);
			case CORRECTION -> correctionRepository.findById(targetId).map(Correction::getCorrector);
			// 멤버만 그룹을 신고할 수 있다.
			case GROUP -> groupService.isMember(reporterId, targetId) ? groupService.findGroupOwner(targetId) : Optional.empty();
			// 볼 수 있는 기록에서 내가 볼 수 있는 댓글만 신고할 수 있다.
			case COMMENT -> diaryCommentRepository.findById(targetId)
					.filter(comment -> comment.isVisibleTo(reporterId))
					.filter(comment -> diaryVisibilityService.isVisible(reporterId, comment.getDiary()))
					.map(DiaryComment::getUser);
			case USER -> Optional.ofNullable(profileService.findAllProfileById(List.of(targetId)).get(targetId))
					.map(Profile::getUser);
			// 내가 받은 쪽지만 신고할 수 있다.
			case MESSAGE -> messageRepository.findById(targetId)
					.filter(message -> !message.isSentBy(reporterId) && message.isVisibleTo(reporterId))
					.map(Message::getSender);
			// 내 AI와 자기소개는 자동 검수로만 신고함에 올라온다.
			case AI_PROFILE, BIO -> Optional.empty();
		};
	}

	private String blankToNull(String value) {
		return value == null || value.isBlank() ? null : value.strip();
	}

}
