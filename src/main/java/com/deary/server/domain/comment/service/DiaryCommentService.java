package com.deary.server.domain.comment.service;

import com.deary.server.domain.block.service.BlockService;
import com.deary.server.domain.comment.dto.request.DiaryCommentSaveRequest;
import com.deary.server.domain.comment.dto.response.DiaryCommentFindAllResponse;
import com.deary.server.domain.comment.entity.DiaryComment;
import com.deary.server.domain.comment.event.DiaryCommentCreatedEvent;
import com.deary.server.domain.comment.exception.DiaryCommentErrorCode;
import com.deary.server.domain.comment.repository.DiaryCommentRepository;
import com.deary.server.domain.diary.entity.Diary;
import com.deary.server.domain.diary.exception.DiaryErrorCode;
import com.deary.server.domain.diary.repository.DiaryRepository;
import com.deary.server.domain.diary.service.DiaryVisibilityService;
import com.deary.server.domain.profile.entity.Profile;
import com.deary.server.domain.profile.service.ProfileService;
import com.deary.server.domain.report.entity.ReportTargetType;
import com.deary.server.domain.report.service.ReportService;
import com.deary.server.domain.user.service.UserService;
import com.deary.server.global.exception.CustomException;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 기록 댓글. 볼 수 있는 사람 누구나 달 수 있고 나만 보기 기록에는 없다. 지우면 완전히 삭제한다.
 */
@Service
@RequiredArgsConstructor
public class DiaryCommentService {

	private final DiaryCommentRepository diaryCommentRepository;
	private final DiaryRepository diaryRepository;
	private final DiaryVisibilityService diaryVisibilityService;
	private final BlockService blockService;
	private final ReportService reportService;
	private final UserService userService;
	private final ProfileService profileService;
	private final ApplicationEventPublisher eventPublisher;

	@Transactional(readOnly = true)
	public DiaryCommentFindAllResponse findAllDiaryComment(Long userId, Long diaryId, Long cursor, int size) {
		Diary diary = findCommentableDiary(userId, diaryId);
		List<DiaryComment> fetched = diaryCommentRepository.findAllDiaryComment(userId, diaryId, cursor, Limit.of(size + 1));
		boolean hasNext = fetched.size() > size;
		List<DiaryComment> comments = hasNext ? fetched.subList(0, size) : fetched;
		Map<Long, Profile> profiles = profileService.findAllProfileById(
				comments.stream().map(comment -> comment.getUser().getId()).distinct().toList());
		return new DiaryCommentFindAllResponse(
				comments.stream().map(comment -> toComment(userId, diary, comment, profiles)).toList(),
				hasNext ? comments.getLast().getId() : null);
	}

	@Transactional
	public DiaryCommentFindAllResponse.Comment generateDiaryComment(Long userId, Long diaryId,
			DiaryCommentSaveRequest request) {
		Diary diary = findCommentableDiary(userId, diaryId);
		profileService.findProfile(userId);
		DiaryComment comment = diaryCommentRepository.save(
				DiaryComment.create(diary, userService.findUser(userId), request.content().strip()));
		diaryCommentRepository.flush();
		eventPublisher.publishEvent(new DiaryCommentCreatedEvent(comment.getId(), diaryId, diary.getUser().getId(), userId));
		return toComment(userId, diary, comment, profileService.findAllProfileById(List.of(userId)));
	}

	/**
	 * 내 댓글이거나 내 기록에 달린 댓글이면 완전히 지운다.
	 */
	@Transactional
	public void removeDiaryComment(Long userId, Long commentId) {
		DiaryComment comment = diaryCommentRepository.findById(commentId)
				.orElseThrow(() -> new CustomException(DiaryCommentErrorCode.COMMENT_NOT_FOUND));
		if (!comment.isRemovableBy(userId)) {
			throw new CustomException(DiaryCommentErrorCode.NOT_REMOVABLE);
		}
		diaryCommentRepository.delete(comment);
	}

	/**
	 * 기록 목록·상세에 붙이는 댓글 수(숨김·정지된 사람의 댓글 제외).
	 */
	@Transactional(readOnly = true)
	public Map<Long, Long> countAllDiaryComment(Collection<Long> diaryIds) {
		if (diaryIds.isEmpty()) {
			return Map.of();
		}
		return diaryCommentRepository.countAllDiaryCommentByDiaryIdIn(diaryIds).stream()
				.collect(Collectors.toMap(DiaryCommentRepository.DiaryCommentCount::getDiaryId,
						DiaryCommentRepository.DiaryCommentCount::getCommentCount));
	}

	@Transactional(readOnly = true)
	public long countDiaryComment(Long diaryId) {
		return countAllDiaryComment(List.of(diaryId)).getOrDefault(diaryId, 0L);
	}

	private Diary findCommentableDiary(Long userId, Long diaryId) {
		Diary diary = diaryRepository.findById(diaryId)
				.orElseThrow(() -> new CustomException(DiaryErrorCode.DIARY_NOT_FOUND));
		if (!diaryVisibilityService.isVisible(userId, diary)
				|| blockService.isBlockedBetween(userId, diary.getUser().getId())
				|| reportService.hasReported(userId, ReportTargetType.DIARY, diaryId)) {
			throw new CustomException(DiaryErrorCode.DIARY_NOT_FOUND);
		}
		if (diary.isPrivate()) {
			throw new CustomException(DiaryCommentErrorCode.PRIVATE_DIARY);
		}
		return diary;
	}

	private DiaryCommentFindAllResponse.Comment toComment(Long viewerId, Diary diary, DiaryComment comment,
			Map<Long, Profile> profiles) {
		Long writerId = comment.getUser().getId();
		Profile profile = profiles.get(writerId);
		return new DiaryCommentFindAllResponse.Comment(
				comment.getId(),
				writerId,
				profile == null ? null : profile.getNickname(),
				profile == null ? null : profileService.profileImageUrl(profile),
				comment.getContent(),
				comment.getCreatedAt(),
				diary.isWrittenBy(writerId),
				writerId.equals(viewerId),
				writerId.equals(viewerId) || diary.isWrittenBy(viewerId));
	}

}
