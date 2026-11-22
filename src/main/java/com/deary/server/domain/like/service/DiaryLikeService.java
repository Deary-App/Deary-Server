package com.deary.server.domain.like.service;

import com.deary.server.domain.block.service.BlockService;
import com.deary.server.domain.diary.entity.Diary;
import com.deary.server.domain.diary.exception.DiaryErrorCode;
import com.deary.server.domain.diary.repository.DiaryRepository;
import com.deary.server.domain.diary.service.DiaryVisibilityService;
import com.deary.server.domain.like.dto.response.DiaryLikeFindAllResponse;
import com.deary.server.domain.like.dto.response.DiaryLikeModifyResponse;
import com.deary.server.domain.like.entity.DiaryLike;
import com.deary.server.domain.like.exception.DiaryLikeErrorCode;
import com.deary.server.domain.like.repository.DiaryLikeRepository;
import com.deary.server.domain.profile.entity.Profile;
import com.deary.server.domain.profile.service.ProfileService;
import com.deary.server.domain.report.entity.ReportTargetType;
import com.deary.server.domain.report.service.ReportService;
import com.deary.server.global.exception.CustomException;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 기록 좋아요. 볼 수 있는 기록에만 누를 수 있고 나만 보기 기록에는 없다. 알림은 보내지 않는다.
 */
@Service
@RequiredArgsConstructor
public class DiaryLikeService {

	private final DiaryLikeRepository diaryLikeRepository;
	private final DiaryRepository diaryRepository;
	private final DiaryVisibilityService diaryVisibilityService;
	private final BlockService blockService;
	private final ReportService reportService;
	private final ProfileService profileService;

	/**
	 * 좋아요를 누르거나(liked = true) 취소한다. 같은 요청을 여러 번 보내도 결과가 같다.
	 */
	@Transactional
	public DiaryLikeModifyResponse modifyDiaryLike(Long userId, Long diaryId, boolean liked) {
		Diary diary = findLikableDiary(userId, diaryId);
		if (liked) {
			diaryLikeRepository.saveDiaryLikeIfAbsent(diary.getId(), userId);
		} else {
			diaryLikeRepository.deleteDiaryLike(diary.getId(), userId);
		}
		return new DiaryLikeModifyResponse(liked, diaryLikeRepository.countDiaryLikeByDiaryId(diaryId));
	}

	/**
	 * 좋아요 누른 사람. 작성자만 볼 수 있다.
	 */
	@Transactional(readOnly = true)
	public DiaryLikeFindAllResponse findAllDiaryLike(Long userId, Long diaryId, Long cursor, int size) {
		Diary diary = diaryRepository.findById(diaryId)
				.orElseThrow(() -> new CustomException(DiaryErrorCode.DIARY_NOT_FOUND));
		if (!diary.isWrittenBy(userId)) {
			if (!diaryVisibilityService.isVisible(userId, diary)) {
				throw new CustomException(DiaryErrorCode.DIARY_NOT_FOUND);
			}
			throw new CustomException(DiaryLikeErrorCode.AUTHOR_ONLY);
		}
		List<DiaryLike> fetched = diaryLikeRepository.findAllDiaryLikeByDiaryId(userId, diaryId, cursor, Limit.of(size + 1));
		boolean hasNext = fetched.size() > size;
		List<DiaryLike> likes = hasNext ? fetched.subList(0, size) : fetched;
		Map<Long, Profile> profiles = profileService.findAllProfileById(
				likes.stream().map(like -> like.getUser().getId()).toList());
		List<DiaryLikeFindAllResponse.Liker> likers = likes.stream()
				.map(like -> {
					Profile profile = profiles.get(like.getUser().getId());
					return new DiaryLikeFindAllResponse.Liker(
							like.getUser().getId(),
							profile == null ? null : profile.getNickname(),
							profile == null ? null : profileService.profileImageUrl(profile),
							like.getCreatedAt());
				})
				.toList();
		return new DiaryLikeFindAllResponse(likers, hasNext ? likes.getLast().getId() : null);
	}

	/**
	 * 기록 목록·상세에 붙일 좋아요 수와 내가 눌렀는지.
	 */
	@Transactional(readOnly = true)
	public Map<Long, DiaryLikeSummary> findAllDiaryLikeSummary(Long userId, Collection<Long> diaryIds) {
		if (diaryIds.isEmpty()) {
			return Map.of();
		}
		Map<Long, Long> counts = diaryLikeRepository.countAllDiaryLikeByDiaryIdIn(diaryIds).stream()
				.collect(Collectors.toMap(DiaryLikeRepository.DiaryLikeCount::getDiaryId,
						DiaryLikeRepository.DiaryLikeCount::getLikeCount));
		Set<Long> liked = new HashSet<>(diaryLikeRepository.findAllLikedDiaryId(userId, diaryIds));
		return diaryIds.stream().distinct().collect(Collectors.toMap(Function.identity(),
				diaryId -> new DiaryLikeSummary(counts.getOrDefault(diaryId, 0L), liked.contains(diaryId))));
	}

	@Transactional(readOnly = true)
	public DiaryLikeSummary findDiaryLikeSummary(Long userId, Long diaryId) {
		return findAllDiaryLikeSummary(userId, List.of(diaryId)).getOrDefault(diaryId, DiaryLikeSummary.NONE);
	}

	private Diary findLikableDiary(Long userId, Long diaryId) {
		Diary diary = diaryRepository.findById(diaryId)
				.orElseThrow(() -> new CustomException(DiaryErrorCode.DIARY_NOT_FOUND));
		if (!diaryVisibilityService.isVisible(userId, diary)
				|| blockService.isBlockedBetween(userId, diary.getUser().getId())
				|| reportService.hasReported(userId, ReportTargetType.DIARY, diaryId)) {
			throw new CustomException(DiaryErrorCode.DIARY_NOT_FOUND);
		}
		if (diary.isPrivate()) {
			throw new CustomException(DiaryLikeErrorCode.PRIVATE_DIARY);
		}
		return diary;
	}

}
