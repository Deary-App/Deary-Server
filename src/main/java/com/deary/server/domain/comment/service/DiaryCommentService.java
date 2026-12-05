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
import com.deary.server.domain.user.entity.User;
import com.deary.server.domain.user.service.UserService;
import com.deary.server.global.exception.CustomException;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 기록 댓글. 볼 수 있는 사람 누구나 달 수 있고 나만 보기 기록에는 없다. 원댓글 - 답글 두 단계이고 답글은 원댓글에만 단다.
 * 지우면 완전히 삭제하되, 답글이 있는 원댓글은 자리만 남긴다.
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
		List<DiaryComment> fetched = diaryCommentRepository.findAllRootDiaryComment(userId, diaryId, cursor, Limit.of(size + 1));
		boolean hasNext = fetched.size() > size;
		List<DiaryComment> roots = hasNext ? fetched.subList(0, size) : fetched;
		Map<Long, List<DiaryComment>> repliesByParentId = roots.isEmpty() ? Map.of()
				: diaryCommentRepository.findAllReplyDiaryComment(userId, roots.stream().map(DiaryComment::getId).toList())
						.stream()
						.collect(Collectors.groupingBy(reply -> reply.getParent().getId()));
		Map<Long, Profile> profiles = profileService.findAllProfileById(Stream.concat(
						roots.stream(), repliesByParentId.values().stream().flatMap(List::stream))
				.map(comment -> comment.getUser().getId())
				.distinct()
				.toList());
		// 두 조회 사이에 마지막 답글이 지워지면 답글 없는 자리가 남으므로 뺀다. 커서는 빼기 전 원댓글 기준이다.
		return new DiaryCommentFindAllResponse(
				roots.stream()
						.filter(root -> root.isVisibleTo(userId) || repliesByParentId.containsKey(root.getId()))
						.map(root -> toComment(userId, diary, root, profiles,
								repliesByParentId.getOrDefault(root.getId(), List.of()).stream()
										.map(reply -> toComment(userId, diary, reply, profiles, List.of()))
										.toList()))
						.toList(),
				hasNext ? roots.getLast().getId() : null);
	}

	@Transactional
	public DiaryCommentFindAllResponse.Comment generateDiaryComment(Long userId, Long diaryId,
			DiaryCommentSaveRequest request) {
		Diary diary = findCommentableDiary(userId, diaryId);
		profileService.findProfile(userId);
		User user = userService.findUser(userId);
		String content = request.content().strip();
		DiaryComment parent = request.parentId() == null ? null : findReplyableComment(userId, diaryId, request.parentId());
		DiaryComment comment = diaryCommentRepository.save(parent == null
				? DiaryComment.create(diary, user, content)
				: DiaryComment.createReply(parent, user, content));
		diaryCommentRepository.flush();
		// 원댓글 작성자가 이제 이 기록을 볼 수 없으면(그룹을 나감, 기록 작성자와 차단, 기록 신고) 답글 알림을 보내지 않는다.
		Long parentAuthorId = parent == null || !canAccessDiary(parent.getUser().getId(), diary)
				? null : parent.getUser().getId();
		eventPublisher.publishEvent(new DiaryCommentCreatedEvent(comment.getId(), diaryId, diary.getUser().getId(), userId,
				parent == null ? null : parent.getId(), parentAuthorId, content));
		return toComment(userId, diary, comment, profileService.findAllProfileById(List.of(userId)), List.of());
	}

	/**
	 * 내 댓글이거나 내 기록에 달린 댓글이면 지운다. 답글이 있는 원댓글은 자리만 남기고 본문을 비운다.
	 * 자리만 남은 원댓글의 마지막 답글을 지우면 원댓글 자리도 지운다.
	 */
	@Transactional
	public void removeDiaryComment(Long userId, Long commentId) {
		DiaryComment comment = diaryCommentRepository.findDiaryCommentForUpdate(commentId)
				.filter(found -> !found.isDeleted())
				.orElseThrow(() -> new CustomException(DiaryCommentErrorCode.COMMENT_NOT_FOUND));
		if (!comment.isRemovableBy(userId)) {
			throw new CustomException(DiaryCommentErrorCode.NOT_REMOVABLE);
		}
		if (!comment.isReply()) {
			if (diaryCommentRepository.existsDiaryCommentByParentId(comment.getId())) {
				comment.markDeleted(Instant.now());
			} else {
				diaryCommentRepository.delete(comment);
			}
			return;
		}
		DiaryComment parent = diaryCommentRepository.findDiaryCommentForUpdate(comment.getParent().getId())
				.orElseThrow(() -> new CustomException(DiaryCommentErrorCode.COMMENT_NOT_FOUND));
		diaryCommentRepository.delete(comment);
		diaryCommentRepository.flush();
		if (parent.isDeleted() && !diaryCommentRepository.existsDiaryCommentByParentId(parent.getId())) {
			diaryCommentRepository.delete(parent);
		}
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
		if (!canAccessDiary(userId, diary)) {
			throw new CustomException(DiaryErrorCode.DIARY_NOT_FOUND);
		}
		if (diary.isPrivate()) {
			throw new CustomException(DiaryCommentErrorCode.PRIVATE_DIARY);
		}
		return diary;
	}

	/**
	 * 볼 수 있고, 기록 작성자와 서로 차단하지 않았고, 내가 신고하지 않은 기록인지.
	 */
	private boolean canAccessDiary(Long userId, Diary diary) {
		return diaryVisibilityService.isVisible(userId, diary)
				&& !blockService.isBlockedBetween(userId, diary.getUser().getId())
				&& !reportService.hasReported(userId, ReportTargetType.DIARY, diary.getId());
	}

	/**
	 * 답글을 달 원댓글. 볼 수 없는 댓글이면 COMMENT_NOT_FOUND, 답글이거나 자리만 남은 원댓글이면 COMMENT_REPLY_NOT_ALLOWED.
	 * 원댓글 삭제와 엇갈리지 않도록 원댓글을 잠근다.
	 */
	private DiaryComment findReplyableComment(Long userId, Long diaryId, Long parentId) {
		DiaryComment parent = diaryCommentRepository.findDiaryCommentForUpdate(parentId)
				.filter(found -> found.getDiary().getId().equals(diaryId))
				.filter(found -> !blockService.isBlockedBetween(userId, found.getUser().getId()))
				.filter(found -> !reportService.hasReported(userId, ReportTargetType.COMMENT, found.getId()))
				.orElseThrow(() -> new CustomException(DiaryCommentErrorCode.COMMENT_NOT_FOUND));
		if (parent.isReply() || parent.isDeleted()) {
			throw new CustomException(DiaryCommentErrorCode.REPLY_NOT_ALLOWED);
		}
		if (!parent.isVisibleTo(userId)) {
			throw new CustomException(DiaryCommentErrorCode.COMMENT_NOT_FOUND);
		}
		return parent;
	}

	/**
	 * 내가 내용을 볼 수 없는 원댓글(삭제·숨김·정지된 사람의 댓글)은 작성자 정보와 본문을 비운 자리로 내려준다.
	 */
	private DiaryCommentFindAllResponse.Comment toComment(Long viewerId, Diary diary, DiaryComment comment,
			Map<Long, Profile> profiles, List<DiaryCommentFindAllResponse.Comment> replies) {
		Long parentId = comment.isReply() ? comment.getParent().getId() : null;
		if (!comment.isVisibleTo(viewerId)) {
			// 숨김·정지로 내용만 가린 자리는 기록 작성자가 지울 수 있다. 이미 지운 자리는 지울 수 없다.
			return new DiaryCommentFindAllResponse.Comment(comment.getId(), parentId, true, null, null, null, "",
					comment.getCreatedAt(), false, false, !comment.isDeleted() && comment.isRemovableBy(viewerId), replies);
		}
		Long writerId = comment.getUser().getId();
		Profile profile = profiles.get(writerId);
		return new DiaryCommentFindAllResponse.Comment(
				comment.getId(),
				parentId,
				false,
				writerId,
				profile == null ? null : profile.getNickname(),
				profile == null ? null : profileService.profileImageUrl(profile),
				comment.getContent(),
				comment.getCreatedAt(),
				diary.isWrittenBy(writerId),
				writerId.equals(viewerId),
				writerId.equals(viewerId) || diary.isWrittenBy(viewerId),
				replies);
	}

}
