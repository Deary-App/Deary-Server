package com.deary.server.domain.diary.service;

import com.deary.server.domain.block.service.BlockService;
import com.deary.server.domain.comment.service.DiaryCommentService;
import com.deary.server.domain.correction.dto.response.PublicCorrectionResponse;
import com.deary.server.domain.correction.entity.CorrectionProgress;
import com.deary.server.domain.correction.entity.CorrectionRequest;
import com.deary.server.domain.correction.repository.CorrectionRequestRepository;
import com.deary.server.domain.correction.service.CorrectionService;
import com.deary.server.domain.diary.dto.response.DiaryAuthorResponse;
import com.deary.server.domain.diary.dto.response.DiaryPhotoResponse;
import com.deary.server.domain.diary.dto.response.PublicDiaryFindAllByMonthResponse;
import com.deary.server.domain.diary.dto.response.PublicDiaryFindAllResponse;
import com.deary.server.domain.group.exception.GroupErrorCode;
import com.deary.server.domain.group.service.GroupService;
import com.deary.server.domain.like.service.DiaryLikeService;
import com.deary.server.domain.like.service.DiaryLikeSummary;
import com.deary.server.domain.diary.dto.response.PublicDiaryFindResponse;
import com.deary.server.domain.diary.entity.Diary;
import com.deary.server.domain.diary.entity.DiaryPhoto;
import com.deary.server.domain.diary.exception.DiaryErrorCode;
import com.deary.server.domain.diary.repository.DiaryPhotoRepository;
import com.deary.server.domain.diary.repository.DiaryRepository;
import com.deary.server.domain.profile.entity.Language;
import com.deary.server.domain.profile.entity.Profile;
import com.deary.server.domain.profile.exception.ProfileErrorCode;
import com.deary.server.domain.profile.service.ProfileService;
import com.deary.server.domain.report.entity.ReportTargetType;
import com.deary.server.domain.report.service.ReportService;
import com.deary.server.global.exception.CustomException;
import com.deary.server.global.storage.StorageProperties;
import com.deary.server.global.storage.SupabaseStorageClient;
import java.time.DateTimeException;
import java.time.Instant;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class PublicDiaryService {

	private final DiaryRepository diaryRepository;
	private final DiaryPhotoRepository diaryPhotoRepository;
	private final CorrectionRequestRepository correctionRequestRepository;
	private final ProfileService profileService;
	private final CorrectionService correctionService;
	private final BlockService blockService;
	private final DiaryVisibilityService diaryVisibilityService;
	private final GroupService groupService;
	private final DiaryLikeService diaryLikeService;
	private final DiaryCommentService diaryCommentService;
	private final ReportService reportService;
	private final SupabaseStorageClient storageClient;
	private final StorageProperties storageProperties;

	@Transactional(readOnly = true)
	public PublicDiaryFindAllResponse findAllPublicDiary(Long userId, Language language, Long cursor, int size) {
		List<Diary> diaries = diaryRepository.findAllPublicDiary(userId, language, cursor, Limit.of(size + 1));
		return toPage(userId, diaries, size);
	}

	/**
	 * 그룹 탭. 멤버만 볼 수 있고, 멤버가 아니면 그룹이 없는 것과 같이 응답한다.
	 */
	@Transactional(readOnly = true)
	public PublicDiaryFindAllResponse findAllGroupDiary(Long userId, Long groupId, Long cursor, int size) {
		if (!groupService.isMember(userId, groupId)) {
			throw new CustomException(GroupErrorCode.GROUP_NOT_FOUND);
		}
		List<Diary> diaries = diaryRepository.findAllGroupDiary(userId, groupId, cursor, Limit.of(size + 1));
		return toPage(userId, diaries, size);
	}

	@Transactional(readOnly = true)
	public PublicDiaryFindAllResponse findAllPublicDiaryByUser(Long userId, Long authorId, Long cursor, int size) {
		profileService.findProfile(authorId);
		if (blockService.isBlockedBetween(userId, authorId)) {
			throw new CustomException(ProfileErrorCode.PROFILE_NOT_FOUND);
		}
		List<Diary> diaries = diaryRepository.findAllPublicDiaryByUserId(userId, authorId, cursor, Limit.of(size + 1));
		return toPage(userId, diaries, size);
	}

	/**
	 * 한 사용자의 그 달 공개 기록을 날짜순으로 조회한다. 프로필의 기록 모아 보기(이전기록탭과 같은 배열)에 쓴다.
	 */
	@Transactional(readOnly = true)
	public PublicDiaryFindAllByMonthResponse findAllPublicDiaryByUserAndMonth(Long userId, Long authorId, int year,
			int month) {
		YearMonth yearMonth = toYearMonth(year, month);
		profileService.findProfile(authorId);
		if (blockService.isBlockedBetween(userId, authorId)) {
			throw new CustomException(ProfileErrorCode.PROFILE_NOT_FOUND);
		}
		List<Diary> diaries = diaryRepository.findAllPublicDiaryByUserIdAndDiaryDateBetween(
				userId, authorId, yearMonth.atDay(1), yearMonth.atEndOfMonth());
		return new PublicDiaryFindAllByMonthResponse(year, month, toCards(userId, diaries));
	}

	@Transactional(readOnly = true)
	public PublicDiaryFindResponse findPublicDiary(Long userId, Long diaryId) {
		Diary diary = diaryRepository.findById(diaryId)
				.orElseThrow(() -> new CustomException(DiaryErrorCode.DIARY_NOT_FOUND));
		Long authorId = diary.getUser().getId();
		if (!diaryVisibilityService.isVisible(userId, diary)
				|| blockService.isBlockedBetween(userId, authorId)
				|| reportService.hasReported(userId, ReportTargetType.DIARY, diaryId)) {
			throw new CustomException(DiaryErrorCode.DIARY_NOT_FOUND);
		}
		Profile author = profileService.findAllProfileById(List.of(authorId)).get(authorId);
		Map<String, String> urls = signedUrls(diary.getPhotos().stream().map(DiaryPhoto::getStoragePath).toList());
		List<DiaryPhotoResponse> photos = diary.getPhotos().stream()
				.map(photo -> DiaryPhotoResponse.of(photo, urls.get(photo.getStoragePath())))
				.toList();
		Instant now = Instant.now();
		Optional<CorrectionRequest> request = correctionRequestRepository.findCorrectionRequestByDiaryId(diaryId);
		boolean mine = diary.isWrittenBy(userId);
		DiaryLikeSummary like = diaryLikeService.findDiaryLikeSummary(userId, diaryId);
		return new PublicDiaryFindResponse(
				diary.getId(),
				diary.getDiaryDate(),
				diary.getTitle(),
				diary.getContent(),
				diary.getLanguage(),
				photos,
				toAuthor(author),
				request.map(r -> r.progressAt(now)).orElse(CorrectionProgress.WAITING),
				mine,
				!mine && request.map(r -> r.isCorrectableBy(userId, now)).orElse(false),
				!mine && correctionService.hasCorrected(userId, diaryId),
				correctionService.findPublicCorrection(userId, diaryId, mine)
						.filter(correction -> isVisibleCorrection(userId, correction))
						.orElse(null),
				like.likeCount(),
				like.likedByMe(),
				diaryCommentService.countDiaryComment(diaryId)
		);
	}

	private PublicDiaryFindAllResponse toPage(Long userId, List<Diary> fetched, int size) {
		boolean hasNext = fetched.size() > size;
		List<Diary> diaries = hasNext ? fetched.subList(0, size) : fetched;
		if (diaries.isEmpty()) {
			return new PublicDiaryFindAllResponse(List.of(), null);
		}
		return new PublicDiaryFindAllResponse(toCards(userId, diaries), hasNext ? diaries.getLast().getId() : null);
	}

	private List<PublicDiaryFindAllResponse.PublicDiaryCard> toCards(Long userId, List<Diary> diaries) {
		if (diaries.isEmpty()) {
			return List.of();
		}
		List<Long> diaryIds = diaries.stream().map(Diary::getId).toList();
		Map<Long, Profile> profiles = profileService.findAllProfileById(
				diaries.stream().map(diary -> diary.getUser().getId()).distinct().toList());
		Map<Long, String> firstPhotoPaths = diaryPhotoRepository.findAllDiaryPhotoByDiaryIdInAndSortOrder(diaryIds, 0)
				.stream()
				.collect(Collectors.toMap(photo -> photo.getDiary().getId(), DiaryPhoto::getStoragePath));
		Map<Long, CorrectionRequest> requests = correctionRequestRepository.findAllCorrectionRequestByDiaryIdIn(diaryIds)
				.stream()
				.collect(Collectors.toMap(request -> request.getDiary().getId(), Function.identity()));
		Map<String, String> urls = signedUrls(List.copyOf(firstPhotoPaths.values()));
		Map<Long, DiaryLikeSummary> likes = diaryLikeService.findAllDiaryLikeSummary(userId, diaryIds);
		Map<Long, Long> commentCounts = diaryCommentService.countAllDiaryComment(diaryIds);
		Instant now = Instant.now();
		return diaries.stream()
				.map(diary -> new PublicDiaryFindAllResponse.PublicDiaryCard(
						diary.getId(),
						diary.getDiaryDate(),
						diary.getTitle(),
						diary.getLanguage(),
						urls.get(firstPhotoPaths.get(diary.getId())),
						toAuthor(profiles.get(diary.getUser().getId())),
						requests.containsKey(diary.getId())
								? requests.get(diary.getId()).progressAt(now)
								: CorrectionProgress.WAITING,
						likes.getOrDefault(diary.getId(), DiaryLikeSummary.NONE).likeCount(),
						likes.getOrDefault(diary.getId(), DiaryLikeSummary.NONE).likedByMe(),
						commentCounts.getOrDefault(diary.getId(), 0L)))
				.toList();
	}

	private YearMonth toYearMonth(int year, int month) {
		try {
			return YearMonth.of(year, month);
		} catch (DateTimeException exception) {
			throw new CustomException(DiaryErrorCode.INVALID_MONTH);
		}
	}

	private boolean isVisibleCorrection(Long userId, PublicCorrectionResponse correction) {
		Long correctorId = correction.corrector().userId();
		return (correctorId == null || !blockService.isBlockedBetween(userId, correctorId))
				&& !reportService.hasReported(userId, ReportTargetType.CORRECTION, correction.correctionId());
	}

	private DiaryAuthorResponse toAuthor(Profile profile) {
		if (profile == null) {
			return null;
		}
		return new DiaryAuthorResponse(
				profile.getUserId(),
				profile.getNickname(),
				profileService.profileImageUrl(profile),
				profile.getNationality(),
				profile.getLearningLanguage(),
				profile.getLearningLevel()
		);
	}

	private Map<String, String> signedUrls(List<String> paths) {
		return storageClient.createDownloadUrls(storageProperties.diaryBucket(), paths);
	}

}
