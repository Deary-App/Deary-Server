package com.deary.server.domain.diary.service;

import com.deary.server.domain.ai.service.AiCorrectionService;
import com.deary.server.domain.ai.service.AiCorrectionSettingService;
import com.deary.server.domain.comment.service.DiaryCommentService;
import com.deary.server.domain.correction.entity.CorrectionBadge;
import com.deary.server.domain.correction.entity.CorrectionProgress;
import com.deary.server.domain.correction.entity.CorrectionRequest;
import com.deary.server.domain.correction.repository.CorrectionRequestRepository;
import com.deary.server.domain.correction.service.CorrectionService;
import com.deary.server.domain.diary.dto.request.DiaryAudienceModifyRequest;
import com.deary.server.domain.diary.dto.request.DiarySaveRequest;
import com.deary.server.domain.diary.dto.response.DiaryCreateResponse;
import com.deary.server.domain.diary.dto.response.DiaryFindAllByMonthResponse;
import com.deary.server.domain.diary.dto.response.DiaryFindResponse;
import com.deary.server.domain.diary.dto.response.DiaryPhotoResponse;
import com.deary.server.domain.diary.dto.response.DiaryTodayFindResponse;
import com.deary.server.domain.diary.entity.Diary;
import com.deary.server.domain.diary.entity.DiaryPhoto;
import com.deary.server.domain.diary.event.DiaryCreatedEvent;
import com.deary.server.domain.diary.event.DiaryPublishedEvent;
import com.deary.server.domain.diary.exception.DiaryErrorCode;
import com.deary.server.domain.diary.repository.DiaryPhotoRepository;
import com.deary.server.domain.diary.repository.DiaryRepository;
import com.deary.server.domain.group.entity.Group;
import com.deary.server.domain.group.service.GroupService;
import com.deary.server.domain.like.service.DiaryLikeService;
import com.deary.server.domain.profile.entity.Profile;
import com.deary.server.domain.profile.service.ProfileService;
import com.deary.server.domain.upload.service.StoragePathPolicy;
import com.deary.server.domain.user.entity.User;
import com.deary.server.domain.user.service.UserService;
import com.deary.server.global.exception.CustomException;
import com.deary.server.global.storage.StorageProperties;
import com.deary.server.global.storage.StorageClient;
import java.time.DateTimeException;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class DiaryService {

	private static final ZoneId SERVICE_ZONE = ZoneId.of("Asia/Seoul");

	private final DiaryRepository diaryRepository;
	private final DiaryPhotoRepository diaryPhotoRepository;
	private final CorrectionRequestRepository correctionRequestRepository;
	private final AiCorrectionSettingService aiCorrectionSettingService;
	private final AiCorrectionService aiCorrectionService;
	private final GroupService groupService;
	private final DiaryLikeService diaryLikeService;
	private final DiaryCommentService diaryCommentService;
	private final CorrectionService correctionService;
	private final UserService userService;
	private final ProfileService profileService;
	private final SentenceSplitter sentenceSplitter;
	private final StoragePathPolicy storagePathPolicy;
	private final StorageClient storageClient;
	private final StorageProperties storageProperties;
	private final ApplicationEventPublisher eventPublisher;

	@Transactional
	public DiaryCreateResponse generateDiary(Long userId, DiarySaveRequest request) {
		User user = userService.findUser(userId);
		Profile profile = profileService.findProfile(userId);
		LocalDate today = LocalDate.now(SERVICE_ZONE);
		if (diaryRepository.findDiaryByUserIdAndDiaryDate(userId, today).isPresent()) {
			throw new CustomException(DiaryErrorCode.ALREADY_WRITTEN_TODAY);
		}
		validatePhotos(userId, request.photos());
		List<Group> groups = groupService.findAllJoinedGroup(userId, request.groupIdsOrEmpty());
		List<String> sentences = sentenceSplitter.split(request.content());
		if (sentences.isEmpty()) {
			throw new CustomException(DiaryErrorCode.EMPTY_CONTENT);
		}
		Diary diary = Diary.create(user, today, request.title().strip(), request.content().strip(),
				profile.getLearningLanguage(), request.publicOrDefault());
		diary.changeAudience(request.publicOrDefault(), groups);
		request.photos().forEach(photo -> diary.addPhoto(photo.path(), new DiaryPhoto.Layout(
				photo.positionX(), photo.positionY(), photo.scale(), photo.rotation(), photo.shape())));
		sentences.forEach(diary::addSentence);
		try {
			diaryRepository.saveAndFlush(diary);
			CorrectionRequest correctionRequest = CorrectionRequest.open(diary);
			Duration aiWaiting = findAiWaitingDuration(userId, diary);
			if (aiWaiting != null) {
				correctionRequest.scheduleAi(diary.getCreatedAt().plus(aiWaiting));
			}
			correctionRequestRepository.saveAndFlush(correctionRequest);
		} catch (DataIntegrityViolationException exception) {
			throw new CustomException(DiaryErrorCode.ALREADY_WRITTEN_TODAY);
		}
		if (diary.isPrivate()) {
			// 나만 보기는 자동 검수를 하지 않고, AI가 바로 교정한다(하루 횟수 안에서).
			aiCorrectionService.registerPrivateAiCorrection(userId, diary.getId());
		} else {
			eventPublisher.publishEvent(new DiaryCreatedEvent(diary.getId(), userId));
		}
		String firstPhotoPath = diary.getPhotos().getFirst().getStoragePath();
		return new DiaryCreateResponse(diary.getId(), signedUrls(List.of(firstPhotoPath)).get(firstPhotoPath));
	}

	@Transactional(readOnly = true)
	public DiaryTodayFindResponse findTodayDiary(Long userId) {
		LocalDate today = LocalDate.now(SERVICE_ZONE);
		return diaryRepository.findDiaryByUserIdAndDiaryDate(userId, today)
				.map(diary -> new DiaryTodayFindResponse(today, true, diary.getId()))
				.orElseGet(() -> new DiaryTodayFindResponse(today, false, null));
	}

	@Transactional(readOnly = true)
	public DiaryFindResponse findMyDiary(Long userId, Long diaryId) {
		Diary diary = findOwnedDiary(userId, diaryId);
		Map<String, String> urls = signedUrls(diary.getPhotos().stream().map(DiaryPhoto::getStoragePath).toList());
		List<DiaryPhotoResponse> photos = diary.getPhotos().stream()
				.map(photo -> DiaryPhotoResponse.of(photo, urls.get(photo.getStoragePath())))
				.toList();
		Optional<CorrectionRequest> correctionRequest = correctionRequestRepository.findCorrectionRequestByDiaryId(diary.getId());
		Instant now = Instant.now();
		return new DiaryFindResponse(
				diary.getId(),
				diary.getDiaryDate(),
				diary.getTitle(),
				diary.getContent(),
				diary.getLanguage(),
				diary.isPublic(),
				List.copyOf(diary.groupIds()),
				photos,
				progressOf(diary.getId()),
				correctionService.findAllCorrectionBadge(List.of(diary.getId())).get(diary.getId()),
				correctionRequest.map(CorrectionRequest::isAiFailed).orElse(false),
				correctionRequest.map(request -> request.isAiCorrectingAt(now)).orElse(false),
				diaryLikeService.findDiaryLikeSummary(userId, diary.getId()).likeCount(),
				diaryCommentService.countDiaryComment(diary.getId())
		);
	}

	/**
	 * 공개 범위를 바꾼다. 교정하던 사람이 더 볼 수 없으면 그 교정은 취소되고,
	 * 나만 보기로 바꾸면 탐색에서 바로 빠지며 교정 전이면 AI가 바로 교정한다(하루 횟수 안에서).
	 * 전체 공개로 바꾸면 자동 검수를 하고, 교정 전이면 다시 교정 요청이 열린다.
	 */
	@Transactional
	public DiaryFindResponse modifyDiaryAudience(Long userId, Long diaryId, DiaryAudienceModifyRequest request) {
		Diary diary = findOwnedDiary(userId, diaryId);
		List<Group> groups = groupService.findAllJoinedGroup(userId, request.groupIdsOrEmpty());
		Set<Long> groupIds = groups.stream().map(Group::getId).collect(Collectors.toSet());
		if (diary.isPublic() == request.isPublic() && diary.groupIds().equals(groupIds)) {
			return findMyDiary(userId, diaryId);
		}
		boolean wasPrivate = diary.isPrivate();
		diary.changeAudience(request.isPublic(), groups);
		diaryRepository.flush();
		correctionService.handleAudienceChange(diaryId, findAiWaitingDuration(userId, diary));
		if (diary.isPrivate()) {
			aiCorrectionService.registerPrivateAiCorrection(userId, diaryId);
		} else if (wasPrivate) {
			eventPublisher.publishEvent(new DiaryPublishedEvent(diaryId));
		}
		return findMyDiary(userId, diaryId);
	}

	/**
	 * 멤버가 그룹을 나갔거나 내보내지면 그 사람이 이 그룹에 공개한 기록에서 그룹 공개를 뺀다(남은 범위가 없으면 나만 보기).
	 * 그 사람이 맡고 있던 교정 중 더 볼 수 없게 된 것도 푼다. 남긴 댓글·좋아요는 그대로 둔다.
	 */
	@Transactional
	public void handleGroupMemberLeft(Long groupId, Long userId) {
		removeGroupFromDiaries(groupId, diaryRepository.findAllDiaryByGroupId(groupId, userId));
		correctionService.removeAllInvisibleClaim(userId);
	}

	/**
	 * 그룹이 삭제되면 이 그룹에 공개한 기록에서 그룹 공개를 빼고, 멤버들이 맡고 있던 교정 중 더 볼 수 없는 것을 푼다.
	 */
	@Transactional
	public void handleGroupDeleted(Long groupId, List<Long> memberUserIds) {
		removeGroupFromDiaries(groupId, diaryRepository.findAllDiaryByGroupId(groupId, null));
		memberUserIds.forEach(correctionService::removeAllInvisibleClaim);
	}

	// 공개 범위가 줄어든 기록마다 교정 선점·AI 예약을 다시 맞춘다. 나만 보기가 돼도 하루 횟수를 쓰는 AI 교정은 하지 않는다.
	private void removeGroupFromDiaries(Long groupId, List<Diary> diaries) {
		diaries.forEach(diary -> diary.removeGroup(groupId));
		diaryRepository.flush();
		diaries.forEach(diary -> correctionService.handleAudienceChange(diary.getId(),
				findAiWaitingDuration(diary.getUser().getId(), diary)));
	}

	/**
	 * AI 교정 예약까지 기다리는 시간. 작성자의 AI 교정이 꺼져 있거나 나만 보기면 null이다.
	 * 전체 공개면 내 기다리는 시간, 그룹에 공개했으면 그 그룹들의 기다리는 시간 중 가장 짧은 시간을 쓴다.
	 */
	private Duration findAiWaitingDuration(Long userId, Diary diary) {
		if (diary.isPrivate()) {
			return null;
		}
		Optional<Duration> mine = aiCorrectionSettingService.findEnabledWaitingDuration(userId);
		if (mine.isEmpty()) {
			return null;
		}
		return Stream.concat(
						diary.isPublic() ? Stream.of(mine.get()) : Stream.empty(),
						diary.getDiaryGroups().stream().map(diaryGroup -> diaryGroup.getGroup().getAiWaitingTime().getDuration()))
				.min(Comparator.naturalOrder())
				.orElse(null);
	}

	@Transactional
	public void removeDiary(Long userId, Long diaryId) {
		Diary diary = findOwnedDiary(userId, diaryId);
		List<String> paths = diary.getPhotos().stream().map(DiaryPhoto::getStoragePath).toList();
		diaryRepository.delete(diary);
		diaryRepository.flush();
		storageClient.removeFiles(storageProperties.diaryBucket(), paths);
	}

	@Transactional(readOnly = true)
	public DiaryFindAllByMonthResponse findAllDiaryByMonth(Long userId, int year, int month) {
		YearMonth yearMonth = toYearMonth(year, month);
		List<Diary> diaries = diaryRepository.findAllDiaryByUserIdAndDiaryDateBetweenOrderByDiaryDateAsc(
				userId, yearMonth.atDay(1), yearMonth.atEndOfMonth());
		List<Long> diaryIds = diaries.stream().map(Diary::getId).toList();
		Map<Long, String> firstPhotoPaths = diaryIds.isEmpty() ? Map.of()
				: diaryPhotoRepository.findAllDiaryPhotoByDiaryIdInAndSortOrder(diaryIds, 0).stream()
						.collect(Collectors.toMap(photo -> photo.getDiary().getId(), DiaryPhoto::getStoragePath));
		Map<Long, CorrectionRequest> requests = diaryIds.isEmpty() ? Map.of()
				: correctionRequestRepository.findAllCorrectionRequestByDiaryIdIn(diaryIds).stream()
						.collect(Collectors.toMap(request -> request.getDiary().getId(), Function.identity()));
		Map<String, String> urls = signedUrls(List.copyOf(firstPhotoPaths.values()));
		Map<Long, CorrectionBadge> badges = correctionService.findAllCorrectionBadge(diaryIds);
		Instant now = Instant.now();
		List<DiaryFindAllByMonthResponse.DiarySummary> summaries = diaries.stream()
				.map(diary -> new DiaryFindAllByMonthResponse.DiarySummary(
						diary.getId(),
						diary.getDiaryDate(),
						diary.getTitle(),
						diary.isPrivate(),
						urls.get(firstPhotoPaths.get(diary.getId())),
						requests.containsKey(diary.getId())
								? requests.get(diary.getId()).progressAt(now)
								: CorrectionProgress.WAITING,
						badges.get(diary.getId())))
				.toList();
		return new DiaryFindAllByMonthResponse(year, month, summaries);
	}

	private Diary findOwnedDiary(Long userId, Long diaryId) {
		return diaryRepository.findById(diaryId)
				.filter(diary -> diary.isWrittenBy(userId))
				.orElseThrow(() -> new CustomException(DiaryErrorCode.DIARY_NOT_FOUND));
	}

	private CorrectionProgress progressOf(Long diaryId) {
		return correctionRequestRepository.findCorrectionRequestByDiaryId(diaryId)
				.map(request -> request.progressAt(Instant.now()))
				.orElse(CorrectionProgress.WAITING);
	}

	private void validatePhotos(Long userId, List<DiarySaveRequest.Photo> photos) {
		Set<String> paths = new HashSet<>();
		for (DiarySaveRequest.Photo photo : photos) {
			if (!storagePathPolicy.isOwnedDiaryImagePath(userId, photo.path()) || !paths.add(photo.path())
					|| !storageClient.isUploadedImageValid(storageProperties.diaryBucket(), photo.path())) {
				throw new CustomException(DiaryErrorCode.INVALID_PHOTO);
			}
		}
	}

	private Map<String, String> signedUrls(List<String> paths) {
		return storageClient.createDownloadUrls(storageProperties.diaryBucket(), paths);
	}

	private YearMonth toYearMonth(int year, int month) {
		try {
			return YearMonth.of(year, month);
		} catch (DateTimeException exception) {
			throw new CustomException(DiaryErrorCode.INVALID_MONTH);
		}
	}

}
