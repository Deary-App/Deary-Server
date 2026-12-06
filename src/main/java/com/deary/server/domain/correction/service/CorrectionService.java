package com.deary.server.domain.correction.service;

import com.deary.server.domain.ai.entity.AiProfileInfo;
import com.deary.server.domain.ai.service.AiCorrectionUsageResult;
import com.deary.server.domain.ai.service.AiCorrectionUsageService;
import com.deary.server.domain.ai.service.AiProfileService;
import com.deary.server.domain.block.service.BlockService;
import com.deary.server.domain.correction.dto.request.CorrectionSaveRequest;
import com.deary.server.domain.correction.dto.response.CollectedStarCreateResponse;
import com.deary.server.domain.correction.dto.response.CorrectionClaimResponse;
import com.deary.server.domain.correction.dto.response.CorrectionCreateResponse;
import com.deary.server.domain.correction.dto.response.CorrectionFindAllResponse;
import com.deary.server.domain.correction.dto.response.CorrectionFindResponse;
import com.deary.server.domain.correction.dto.response.CorrectionReactionCreateResponse;
import com.deary.server.domain.correction.dto.response.PublicCorrectionResponse;
import com.deary.server.domain.correction.entity.Correction;
import com.deary.server.domain.correction.entity.CorrectionBadge;
import com.deary.server.domain.correction.entity.CorrectionItem;
import com.deary.server.domain.correction.entity.CorrectionReaction;
import com.deary.server.domain.correction.entity.CorrectionReactionType;
import com.deary.server.domain.correction.entity.CorrectionRequest;
import com.deary.server.domain.correction.entity.CorrectionRequestStatus;
import com.deary.server.domain.correction.event.AiCorrectionFailedEvent;
import com.deary.server.domain.correction.event.AiCorrectionRequestedEvent;
import com.deary.server.domain.correction.event.CorrectionCompletedEvent;
import com.deary.server.domain.correction.event.CorrectionReactionCreatedEvent;
import com.deary.server.domain.correction.exception.CorrectionErrorCode;
import com.deary.server.domain.correction.repository.CorrectionReactionRepository;
import com.deary.server.domain.correction.repository.CorrectionRepository;
import com.deary.server.domain.correction.repository.CorrectionRequestRepository;
import com.deary.server.domain.diary.dto.response.DiaryAuthorResponse;
import com.deary.server.domain.diary.entity.Diary;
import com.deary.server.domain.diary.entity.DiarySentence;
import com.deary.server.domain.diary.exception.DiaryErrorCode;
import com.deary.server.domain.diary.service.DiaryVisibilityService;
import com.deary.server.domain.profile.entity.Profile;
import com.deary.server.domain.profile.service.ProfileService;
import com.deary.server.domain.report.entity.ReportTargetType;
import com.deary.server.domain.report.service.ReportService;
import com.deary.server.domain.user.entity.User;
import com.deary.server.domain.user.service.UserService;
import com.deary.server.global.exception.CommonErrorCode;
import com.deary.server.global.exception.CustomException;
import java.time.Duration;
import java.time.Instant;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Limit;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@EnableConfigurationProperties(CorrectionProperties.class)
public class CorrectionService {

	private static final int EXCERPT_LENGTH = 50;
	private static final int COMMENT_MAX_LENGTH = 1000;
	private static final int SENTENCE_MAX_LENGTH = 2000;

	private final CorrectionRequestRepository correctionRequestRepository;
	private final CorrectionRepository correctionRepository;
	private final UserService userService;
	private final ProfileService profileService;
	private final CorrectionProperties correctionProperties;
	private final BlockService blockService;
	private final ReportService reportService;
	private final CorrectionReactionRepository correctionReactionRepository;
	private final ApplicationEventPublisher eventPublisher;
	private final AiProfileService aiProfileService;
	private final DiaryVisibilityService diaryVisibilityService;
	private final AiCorrectionUsageService aiCorrectionUsageService;

	@Transactional
	public CorrectionClaimResponse handleClaim(Long userId, Long diaryId) {
		User corrector = userService.findUser(userId);
		profileService.findProfile(userId);
		CorrectionRequest request = findRequest(diaryId);
		Diary diary = request.getDiary();
		validateVisible(userId, diary);
		if (diary.isWrittenBy(userId)) {
			throw new CustomException(CorrectionErrorCode.OWN_DIARY);
		}
		if (request.getStatus() == CorrectionRequestStatus.COMPLETED) {
			throw new CustomException(CorrectionErrorCode.ALREADY_COMPLETED);
		}
		Instant now = Instant.now();
		if (request.isClaimActiveAt(now) && !request.isClaimedActiveBy(userId, now)) {
			throw new CustomException(CorrectionErrorCode.ALREADY_CLAIMED);
		}
		// 이미 맡고 있으면 맡은 시간을 늘리지 않고 그대로 돌려준다.
		if (!request.isClaimedActiveBy(userId, now)) {
			releaseOtherClaims(userId, request);
			request.claim(corrector, now.plus(correctionProperties.claimDuration()));
		}
		try {
			correctionRequestRepository.flush();
		} catch (ObjectOptimisticLockingFailureException exception) {
			throw new CustomException(CorrectionErrorCode.ALREADY_CLAIMED);
		}
		List<CorrectionClaimResponse.SentenceResponse> sentences = diary.getSentences().stream()
				.map(sentence -> new CorrectionClaimResponse.SentenceResponse(
						sentence.getId(), sentence.getSentenceIndex(), sentence.getContent()))
				.toList();
		return new CorrectionClaimResponse(
				diary.getId(),
				diary.getTitle(),
				toAuthor(diary.getUser().getId()),
				request.getClaimExpiresAt(),
				sentences
		);
	}

	@Transactional
	public void removeClaim(Long userId, Long diaryId) {
		CorrectionRequest request = findRequest(diaryId);
		if (request.isClaimedActiveBy(userId, Instant.now())) {
			request.release();
		}
	}

	@Transactional
	public CorrectionCreateResponse generateCorrection(Long userId, Long diaryId, CorrectionSaveRequest saveRequest) {
		User corrector = userService.findUser(userId);
		CorrectionRequest request = findRequest(diaryId);
		validateVisible(userId, request.getDiary());
		Instant now = Instant.now();
		if (request.getStatus() == CorrectionRequestStatus.COMPLETED) {
			throw new CustomException(CorrectionErrorCode.ALREADY_COMPLETED);
		}
		if (!request.isClaimedActiveBy(userId, now)) {
			throw new CustomException(CorrectionErrorCode.CLAIM_NOT_ACTIVE);
		}
		Diary diary = request.getDiary();
		Map<Long, DiarySentence> sentences = diary.getSentences().stream()
				.collect(Collectors.toMap(DiarySentence::getId, Function.identity()));
		validateItems(sentences, saveRequest.items());
		Correction correction = Correction.create(request, corrector, saveRequest.comment().strip());
		for (CorrectionSaveRequest.Item item : saveRequest.items()) {
			correction.addItem(
					sentences.get(item.sentenceId()),
					item.changed(),
					item.changed() ? item.correctedContent().strip() : null,
					blankToNull(item.reason())
			);
		}
		request.complete(now);
		try {
			correctionRepository.saveAndFlush(correction);
		} catch (DataIntegrityViolationException | ObjectOptimisticLockingFailureException exception) {
			throw new CustomException(CorrectionErrorCode.ALREADY_COMPLETED);
		}
		eventPublisher.publishEvent(CorrectionCompletedEvent.byHuman(correction.getId(), diary.getId(), diary.getUser().getId(), userId));
		Profile author = profileService.findAllProfileById(List.of(diary.getUser().getId())).get(diary.getUser().getId());
		return new CorrectionCreateResponse(
				correction.getId(),
				diary.getId(),
				author == null ? null : profileService.profileImageUrl(author)
		);
	}

	@Transactional(readOnly = true)
	public CorrectionFindResponse findCorrectionOfMyDiary(Long userId, Long diaryId) {
		CorrectionRequest request = findRequest(diaryId);
		if (!request.getDiary().isWrittenBy(userId)) {
			throw new CustomException(DiaryErrorCode.DIARY_NOT_FOUND);
		}
		Correction correction = correctionRepository.findCorrectionWithItemsByDiaryId(diaryId)
				.filter(found -> found.isVisibleTo(userId))
				.orElseThrow(() -> new CustomException(CorrectionErrorCode.CORRECTION_NOT_FOUND));
		return new CorrectionFindResponse(
				correction.getId(),
				diaryId,
				toCorrector(correction, request.getDiary().getUser().getId()),
				correction.getComment(),
				correction.getCreatedAt(),
				correction.getReadAt(),
				toItems(correction),
				correctionReactionRepository.findAllTypeByCorrectionIdAndSenderId(correction.getId(), userId)
		);
	}

	@Transactional(readOnly = true)
	/**
	 * 공개 기록 상세에 보여 줄 교정 결과. 작성자가 결과를 읽기 전에는 교정한 본인과 작성자에게만 보여 주고,
	 * 다른 사람에게는 교정 전 원문만 보이게 한다.
	 */
	public Optional<PublicCorrectionResponse> findPublicCorrection(Long viewerId, Long diaryId, boolean viewerIsAuthor) {
		return correctionRepository.findCorrectionWithItemsByDiaryId(diaryId)
				.filter(correction -> correction.isVisibleTo(viewerId))
				.filter(correction -> correction.getReadAt() != null || viewerIsAuthor
						|| Objects.equals(correction.getCorrectorId(), viewerId))
				.map(correction -> new PublicCorrectionResponse(
						correction.getId(),
						toCorrector(correction, correction.getRequest().getDiary().getUser().getId()),
						correction.getComment(),
						correction.getCreatedAt(),
						toItems(correction)));
	}

	@Transactional
	public void modifyCorrectionRead(Long userId, Long diaryId) {
		findCorrectionOfOwnedDiary(userId, diaryId).markRead(Instant.now());
	}

	@Transactional(readOnly = true)
	public CorrectionFindAllResponse findAllMyCorrection(Long userId, Long cursor, int size) {
		List<Correction> fetched = correctionRepository.findAllCorrectionByCorrectorId(userId, cursor, Limit.of(size + 1));
		boolean hasNext = fetched.size() > size;
		List<Correction> corrections = hasNext ? fetched.subList(0, size) : fetched;
		Map<Long, List<CorrectionReaction>> reactions = corrections.isEmpty() ? Map.of()
				: correctionReactionRepository.findAllCorrectionReactionByCorrectionIdIn(corrections.stream().map(Correction::getId).toList())
						.stream().collect(Collectors.groupingBy(reaction -> reaction.getCorrection().getId()));
		Map<Long, Profile> authors = corrections.isEmpty() ? Map.of()
				: profileService.findAllProfileById(corrections.stream()
						.map(correction -> correction.getRequest().getDiary().getUser().getId())
						.distinct()
						.toList());
		List<CorrectionFindAllResponse.Activity> activities = corrections.stream()
				.map(correction -> {
					Diary diary = correction.getRequest().getDiary();
					Profile author = authors.get(diary.getUser().getId());
					boolean locked = !diaryVisibilityService.isVisible(userId, diary);
					return new CorrectionFindAllResponse.Activity(
							correction.getId(),
							diary.getId(),
							diary.getDiaryDate(),
							author == null ? null : author.getNickname(),
							locked,
							locked ? null : excerpt(diary.getContent()),
							locked ? null : correction.getComment(),
							correction.getCreatedAt(),
							reactions.getOrDefault(correction.getId(), List.of()).stream().map(CorrectionReaction::getType).distinct().toList(),
							reactions.getOrDefault(correction.getId(), List.of()).stream().anyMatch(reaction -> reaction.getReadAt() == null));
				})
				.toList();
		return new CorrectionFindAllResponse(activities, hasNext ? corrections.getLast().getId() : null);
	}

	/**
	 * 내 기록의 교정에 반응(예: 고마워요)을 보낸다. 같은 종류를 다시 보내면 새로 만들지 않고 처음 보낸 반응을 돌려준다.
	 * 처음 보낼 때만 교정한 사람에게 알림을 보낸다. 교정한 사람과 차단 관계면 반응은 저장하되 알림을 보내지 않고,
	 * 교정한 사람의 목록·홈에서도 보이지 않는다.
	 */
	@Transactional
	public CorrectionReactionCreateResponse generateCorrectionReaction(Long userId, Long diaryId, CorrectionReactionType type) {
		Correction correction = findCorrectionOfOwnedDiary(userId, diaryId);
		if (correction.isAi()) {
			throw new CustomException(CorrectionErrorCode.AI_CORRECTION_REACTION_NOT_ALLOWED);
		}
		Optional<CorrectionReaction> existing = correctionReactionRepository
				.findCorrectionReactionByCorrectionIdAndSenderIdAndType(correction.getId(), userId, type);
		CorrectionReaction reaction = existing.orElseGet(() -> saveCorrectionReaction(correction, userId, type));
		if (existing.isEmpty() && !blockService.isBlockedBetween(userId, correction.getCorrector().getId())) {
			eventPublisher.publishEvent(new CorrectionReactionCreatedEvent(
					diaryId, correction.getCorrector().getId(), userId, type));
		}
		return new CorrectionReactionCreateResponse(reaction.getId(), reaction.getType(), reaction.getCreatedAt());
	}

	/**
	 * 내가 한 교정에 받은 반응을 모두 확인한 것으로 표시한다(내 첨삭 활동 화면 진입 시).
	 */
	@Transactional
	public void modifyAllCorrectionReactionRead(Long userId) {
		correctionReactionRepository.updateAllCorrectionReactionReadByCorrectorId(userId, Instant.now());
	}

	/**
	 * 프로필 종이별 보관함에서 별 하나를 옮긴다. 가장 오래된, 옮기지 않은 내 교정 하나에 옮긴 시각을 남긴다.
	 * 옮길 별이 없으면 바꾸지 않고 지금 숫자만 돌려준다.
	 */
	@Transactional
	public CollectedStarCreateResponse generateCollectedStar(Long userId) {
		boolean collected = correctionRepository.updateOldestUncollectedStarCollected(userId) > 0;
		return new CollectedStarCreateResponse(
				collected,
				correctionRepository.countUncollectedStarByCorrectorId(userId),
				correctionRepository.countCollectedStarByCorrectorId(userId),
				correctionRepository.countCorrectedDiaryByCorrectorId(userId)
		);
	}

	@Transactional(readOnly = true)
	public boolean hasUnreadCorrectionReaction(Long userId) {
		return correctionReactionRepository.existsUnreadCorrectionReactionByCorrectorId(userId);
	}

	@Transactional(readOnly = true)
	public boolean hasUnreadCorrection(Long userId) {
		return correctionRepository.existsUnreadCorrectionByDiaryUserId(userId);
	}

	@Transactional(readOnly = true)
	public Map<Long, CorrectionBadge> findAllCorrectionBadge(Collection<Long> diaryIds) {
		if (diaryIds.isEmpty()) {
			return Map.of();
		}
		Map<Long, CorrectionBadge> badges = new HashMap<>();
		diaryIds.forEach(diaryId -> badges.put(diaryId, CorrectionBadge.NOT_CORRECTED));
		correctionRepository.findAllCorrectionReadStateByDiaryIdIn(diaryIds).forEach(state -> badges.put(
				state.getDiaryId(),
				state.getReadAt() == null ? CorrectionBadge.UNREAD : CorrectionBadge.NONE));
		return badges;
	}

	@Transactional(readOnly = true)
	public boolean hasCorrected(Long userId, Long diaryId) {
		return correctionRepository.existsCorrectionByRequestDiaryIdAndCorrectorId(diaryId, userId);
	}

	/**
	 * 알림함에 보여 줄 AI 교정의 지금 AI 이름(교정 ID별). 사람 교정이거나 지워진 교정은 빠진다.
	 */
	@Transactional(readOnly = true)
	public Map<Long, String> findAllAiName(Collection<Long> correctionIds) {
		if (correctionIds.isEmpty()) {
			return Map.of();
		}
		return correctionRepository.findAllById(correctionIds).stream()
				.filter(correction -> correction.getAiName() != null)
				.collect(Collectors.toMap(Correction::getId, Correction::getAiName));
	}

	@Transactional(readOnly = true)
	public List<Long> findAllAiDueRequestId(Instant now, int limit) {
		return correctionRequestRepository.findAllAiDueRequestId(now, Limit.of(limit));
	}

	/**
	 * AI가 교정을 맡는다. 예정 시각 전이거나, 이미 교정이 끝났거나, 사람이 맡고 있으면 맡지 않는다.
	 * 작성자의 하루 횟수나 서비스 전체 하루 호출 수를 다 썼으면 맡지 않고 다음 날 0시(한국시간)로 미룬다.
	 * 같은 요청을 동시에 맡으려 하면 version 충돌(ObjectOptimisticLockingFailureException)로 한쪽만 성공한다.
	 */
	@Transactional
	public Optional<AiCorrectionTarget> startAiCorrection(Long requestId, Instant now, Duration processingTimeout) {
		CorrectionRequest request = correctionRequestRepository.findById(requestId).orElse(null);
		if (request == null || request.getAiDueAt() == null || request.getAiDueAt().isAfter(now)
				|| request.getStatus() == CorrectionRequestStatus.COMPLETED || request.isClaimActiveAt(now)) {
			return Optional.empty();
		}
		Diary diary = request.getDiary();
		if (diary.isHidden() || diary.getUser().isSuspended()) {
			return Optional.empty();
		}
		userService.findUserForUpdate(diary.getUser().getId());
		if (!aiCorrectionUsageService.registerScheduledAiCorrectionUsage(diary.getUser().getId(), request.getId())
				.isRegistered()) {
			request.scheduleAi(aiCorrectionUsageService.findNextDayStart());
			return Optional.empty();
		}
		request.claimForAi(now.plus(processingTimeout));
		correctionRequestRepository.flush();
		return Optional.of(toAiCorrectionTarget(request));
	}

	/**
	 * 내 기록의 AI 교정을 지금 요청한다(AI에게 바로 받기). 하루 횟수는 같은 사용자의 요청을 잠가서 센다.
	 * 실패한 뒤 다시 요청해도 하루 횟수를 새로 쓴다.
	 * AI가 바로 맡아 "AI가 교정하고 있어요"로 보이고, 커밋된 뒤 따로 AI를 호출한다.
	 */
	@Transactional
	public void handleAiCorrectionRequest(Long userId, Long diaryId, Duration processingTimeout) {
		userService.findUserForUpdate(userId);
		CorrectionRequest request = findRequest(diaryId);
		if (!request.getDiary().isWrittenBy(userId)) {
			throw new CustomException(DiaryErrorCode.DIARY_NOT_FOUND);
		}
		if (request.getStatus() == CorrectionRequestStatus.COMPLETED) {
			throw new CustomException(CorrectionErrorCode.ALREADY_COMPLETED);
		}
		Instant now = Instant.now();
		if (request.isClaimActiveAt(now)) {
			throw new CustomException(CorrectionErrorCode.ALREADY_CLAIMED);
		}
		AiCorrectionUsageResult usage = aiCorrectionUsageService.registerAiCorrectionUsage(userId, request.getId());
		if (usage == AiCorrectionUsageResult.USER_LIMIT_EXCEEDED) {
			throw new CustomException(CorrectionErrorCode.AI_DAILY_LIMIT_EXCEEDED);
		}
		if (usage == AiCorrectionUsageResult.SERVICE_LIMIT_EXCEEDED) {
			throw new CustomException(CorrectionErrorCode.AI_SERVICE_DAILY_LIMIT_EXCEEDED);
		}
		request.requestAiNow(now, now.plus(processingTimeout));
		try {
			correctionRequestRepository.flush();
		} catch (ObjectOptimisticLockingFailureException exception) {
			throw new CustomException(CorrectionErrorCode.ALREADY_CLAIMED);
		}
		eventPublisher.publishEvent(new AiCorrectionRequestedEvent(request.getId()));
	}

	/**
	 * 정한 기간에 써서 아직 교정이 없는 기록을 사람마다 가장 오래된 것 하나씩 돌려준다(작성자 ID → 기록 ID).
	 */
	@Transactional(readOnly = true)
	public Map<Long, Long> findAllUncorrectedDiaryIdByUserId(Instant since, Instant until) {
		Map<Long, Long> diaryIds = new LinkedHashMap<>();
		correctionRequestRepository.findAllUncorrectedRequestCreatedBetween(since, until)
				.forEach(request -> diaryIds.putIfAbsent(request.getDiary().getUser().getId(),
						request.getDiary().getId()));
		return diaryIds;
	}

	/**
	 * 나만 보기 기록을 AI가 바로 교정하게 한다(하루 횟수 안에서). 횟수를 다 썼거나 이미 교정됐거나 누가 교정 중이면
	 * 맡지 않고 false를 돌려준다. 이때 기록은 교정 없이 남고, 다음 날 "AI에게 바로 받기"로 받는다.
	 */
	@Transactional
	public boolean registerPrivateAiCorrection(Long userId, Long diaryId, Duration processingTimeout) {
		userService.findUserForUpdate(userId);
		CorrectionRequest request = findRequest(diaryId);
		Instant now = Instant.now();
		if (request.getStatus() == CorrectionRequestStatus.COMPLETED || request.isClaimActiveAt(now)
				|| !aiCorrectionUsageService.registerAiCorrectionUsage(userId, request.getId()).isRegistered()) {
			return false;
		}
		request.requestAiNow(now, now.plus(processingTimeout));
		correctionRequestRepository.flush();
		eventPublisher.publishEvent(new AiCorrectionRequestedEvent(request.getId()));
		return true;
	}

	/**
	 * 공개 범위가 바뀐 뒤 교정 요청을 맞춘다. 교정하던 사람이 더 볼 수 없으면 맡은 교정을 풀고,
	 * 예약된 AI 교정은 전체 공개면 작성 시각 + 기다리는 시간(AI 교정이 꺼져 있으면 없음)으로, 나만 보기면 지운다.
	 * AI가 지금 교정 중이면 그대로 둔다.
	 *
	 * @param waitingTime AI 교정 기다리는 시간. AI 교정이 꺼져 있으면 null
	 */
	@Transactional
	public void handleAudienceChange(Long diaryId, Duration waitingTime) {
		CorrectionRequest request = findRequest(diaryId);
		if (request.getStatus() == CorrectionRequestStatus.COMPLETED) {
			return;
		}
		Instant now = Instant.now();
		Diary diary = request.getDiary();
		if (request.getClaimedBy() != null && !diaryVisibilityService.isVisible(request.getClaimedBy().getId(), diary)) {
			request.release();
		}
		if (request.isAiCorrectingAt(now)) {
			return;
		}
		request.scheduleAi(diary.isPrivate() || waitingTime == null ? null : diary.getCreatedAt().plus(waitingTime));
	}

	/**
	 * 이 사람이 맡고 있는 교정 중 더 볼 수 없게 된 것(그룹을 나감 등)을 푼다.
	 */
	@Transactional
	public void removeAllInvisibleClaim(Long userId) {
		correctionRequestRepository.findAllCorrectionRequestByClaimedById(userId).stream()
				.filter(request -> !diaryVisibilityService.isVisible(userId, request.getDiary()))
				.forEach(CorrectionRequest::release);
	}

	/**
	 * 이미 AI가 맡아 둔 요청의 교정 내용. AI가 맡은 상태가 아니면(사람이 먼저 맡음 등) 비어 있다.
	 */
	@Transactional(readOnly = true)
	public Optional<AiCorrectionTarget> findAiClaimedTarget(Long requestId) {
		return correctionRequestRepository.findById(requestId)
				.filter(request -> request.isAiCorrectingAt(Instant.now()))
				.map(this::toAiCorrectionTarget);
	}

	/**
	 * AI 교정 결과를 저장한다. 그사이 AI가 맡은 상태가 아니게 됐으면(사람이 먼저 끝냄 등) 결과를 버리고 false를 돌려준다.
	 */
	@Transactional
	public boolean completeAiCorrection(Long requestId, AiCorrectionDraft draft, AiProfileInfo aiProfile,
			Long aiGroupId) {
		aiCorrectionUsageService.modifyAiCorrectionUsageEnded(requestId);
		CorrectionRequest request = correctionRequestRepository.findById(requestId).orElse(null);
		if (request == null || !request.isClaimedByAi()) {
			return false;
		}
		Diary diary = request.getDiary();
		Map<Long, DiarySentence> sentences = diary.getSentences().stream()
				.collect(Collectors.toMap(DiarySentence::getId, Function.identity()));
		// 교정한 시점의 AI 이름·사진을 함께 저장해, 나중에 AI 프로필을 바꿔도 이 교정은 그대로 보이게 한다.
		Correction correction = Correction.createByAi(request, cut(draft.comment(), COMMENT_MAX_LENGTH), aiGroupId,
				aiProfile.name(), aiProfile.imagePath());
		for (AiCorrectionDraft.Item item : draft.items()) {
			correction.addItem(
					sentences.get(item.sentenceId()),
					item.changed(),
					item.changed() ? cut(item.correctedContent(), SENTENCE_MAX_LENGTH) : null,
					null
			);
		}
		request.complete(Instant.now());
		correctionRepository.saveAndFlush(correction);
		eventPublisher.publishEvent(CorrectionCompletedEvent.byAi(correction.getId(), diary.getId(),
				diary.getUser().getId(), aiProfile.name()));
		return true;
	}

	/**
	 * AI 교정이 실패했다. 횟수가 남았으면 잠시 뒤 다시 시도하고, 다 썼으면 사람 교정을 기다리는 상태로 돌린다.
	 * 완전히 실패했을 때 푸시를 받을 수 있으면 알림을 보내고, 아니면 앱을 열 때 팝업으로 알리도록 남겨 둔다.
	 */
	@Transactional
	public void failAiCorrection(Long requestId, int maxAttempts, Duration retryDelay, boolean pushAvailable) {
		CorrectionRequest request = correctionRequestRepository.findById(requestId).orElse(null);
		if (request == null || !request.isClaimedByAi()) {
			return;
		}
		Instant now = Instant.now();
		if (request.getAiAttemptCount() < maxAttempts) {
			request.retryAiAt(now.plus(retryDelay));
			return;
		}
		request.failAi(now);
		aiCorrectionUsageService.modifyAiCorrectionUsageEnded(requestId);
		if (pushAvailable) {
			request.markAiFailureNotified(now);
			eventPublisher.publishEvent(new AiCorrectionFailedEvent(request.getDiary().getId(),
					request.getDiary().getUser().getId()));
		}
	}

	/**
	 * AI 교정 설정이 바뀌면 아직 AI가 맡지 않은 예약 시각을 다시 정한다. waitingTime이 null이면(AI 교정 끔) 예약을 지운다.
	 * 새로 켰을 때는 앞으로 쓸 기록만 예약하므로, 지금 예약이 있는 기록만 다시 계산한다.
	 */
	@Transactional
	public void modifyAllAiSchedule(Long userId, Duration waitingTime) {
		Instant now = Instant.now();
		correctionRequestRepository.findAllAiScheduledRequestByUserId(userId).stream()
				.filter(request -> !(request.isClaimedByAi() && request.isClaimActiveAt(now)))
				.forEach(request -> request.scheduleAi(waitingTime == null
						? null : request.getDiary().getCreatedAt().plus(waitingTime)));
	}

	/**
	 * 푸시로 알리지 못한 AI 교정 실패 중 가장 최근 기록. 앱을 열 때 한 번 팝업으로 알린다.
	 */
	@Transactional(readOnly = true)
	public Long findAiFailureNotNotifiedDiaryId(Long userId) {
		return correctionRequestRepository.findAllAiFailureNotNotifiedDiaryId(userId, Limit.of(1)).stream()
				.findFirst()
				.orElse(null);
	}

	@Transactional
	public void modifyAiFailureNotified(Long userId, Long diaryId) {
		CorrectionRequest request = findRequest(diaryId);
		if (!request.getDiary().isWrittenBy(userId)) {
			throw new CustomException(DiaryErrorCode.DIARY_NOT_FOUND);
		}
		request.markAiFailureNotified(Instant.now());
	}

	@Transactional
	public void handleCorrectorWithdrawal(Long userId) {
		correctionRepository.findAllRequestIdByCorrectorId(userId)
				.forEach(requestId -> correctionRequestRepository.findById(requestId).ifPresent(CorrectionRequest::reopen));
		correctionRequestRepository.findAllCorrectionRequestByClaimedById(userId)
				.forEach(CorrectionRequest::release);
		correctionRequestRepository.flush();
	}

	// 같은 반응이 동시에 두 번 들어오면 unique 제약으로 한 건만 저장된다(차단·신고와 같은 처리).
	private CorrectionReaction saveCorrectionReaction(Correction correction, Long userId, CorrectionReactionType type) {
		try {
			return correctionReactionRepository.saveAndFlush(CorrectionReaction.create(correction, userService.findUser(userId), type));
		} catch (DataIntegrityViolationException exception) {
			throw new CustomException(CommonErrorCode.CONFLICT);
		}
	}

	// 한 사람은 한 번에 일기 하나만 맡는다. 새로 맡으면 전에 맡던 요청(시간이 지난 것 포함)을 푼다.
	private void releaseOtherClaims(Long userId, CorrectionRequest target) {
		correctionRequestRepository.findAllCorrectionRequestByClaimedById(userId).stream()
				.filter(request -> !request.getId().equals(target.getId()))
				.forEach(CorrectionRequest::release);
	}

	private CorrectionRequest findRequest(Long diaryId) {
		return correctionRequestRepository.findCorrectionRequestByDiaryId(diaryId)
				.orElseThrow(() -> new CustomException(DiaryErrorCode.DIARY_NOT_FOUND));
	}

	private void validateVisible(Long userId, Diary diary) {
		// 교정하던 중 작성자가 공개 범위를 바꿔 더 볼 수 없는 경우. 앱은 "작성자가 공개 범위를 바꿔서 교정이 취소됐어요" 팝업 뒤 이전 화면으로 간다.
		if (diaryVisibilityService.isHiddenByAudience(userId, diary)) {
			throw new CustomException(CorrectionErrorCode.AUDIENCE_CHANGED);
		}
		if (!diaryVisibilityService.isVisible(userId, diary)
				|| blockService.isBlockedBetween(userId, diary.getUser().getId())
				|| reportService.hasReported(userId, ReportTargetType.DIARY, diary.getId())) {
			throw new CustomException(DiaryErrorCode.DIARY_NOT_FOUND);
		}
	}

	private Correction findCorrectionOfOwnedDiary(Long userId, Long diaryId) {
		CorrectionRequest request = findRequest(diaryId);
		if (!request.getDiary().isWrittenBy(userId)) {
			throw new CustomException(DiaryErrorCode.DIARY_NOT_FOUND);
		}
		return correctionRepository.findCorrectionByRequestDiaryId(diaryId)
				.filter(correction -> correction.isVisibleTo(userId))
				.orElseThrow(() -> new CustomException(CorrectionErrorCode.CORRECTION_NOT_FOUND));
	}

	private void validateItems(Map<Long, DiarySentence> sentences, List<CorrectionSaveRequest.Item> items) {
		Set<Long> answered = new HashSet<>();
		for (CorrectionSaveRequest.Item item : items) {
			if (!sentences.containsKey(item.sentenceId()) || !answered.add(item.sentenceId())) {
				throw new CustomException(CorrectionErrorCode.INCOMPLETE_ITEMS);
			}
			if (item.changed() && (item.correctedContent() == null || item.correctedContent().isBlank())) {
				throw new CustomException(CorrectionErrorCode.INVALID_ITEM);
			}
		}
		if (answered.size() != sentences.size()) {
			throw new CustomException(CorrectionErrorCode.INCOMPLETE_ITEMS);
		}
	}

	private CorrectionFindResponse.Corrector toCorrector(Correction correction, Long authorId) {
		if (correction.isAi()) {
			return toAiCorrector(correction, authorId);
		}
		Long correctorId = correction.getCorrectorId();
		Profile corrector = profileService.findAllProfileById(List.of(correctorId)).get(correctorId);
		return new CorrectionFindResponse.Corrector(
				correctorId,
				corrector == null ? null : corrector.getNickname(),
				corrector == null ? null : profileService.profileImageUrl(corrector),
				false);
	}

	/**
	 * AI 교정은 보는 사람과 관계없이 교정한 시점의 AI 이름·사진으로 보인다(그룹 AI 교정이면 그룹 AI).
	 * 이 값을 저장하기 전에 만든 교정은 현재 AI 프로필로 보인다.
	 */
	private CorrectionFindResponse.Corrector toAiCorrector(Correction correction, Long authorId) {
		if (correction.getAiName() != null) {
			return new CorrectionFindResponse.Corrector(null, correction.getAiName(),
					aiProfileService.aiProfileImageUrl(correction.getAiImagePath()), true);
		}
		AiProfileInfo aiProfile = correction.getAiGroupId() != null
				? aiProfileService.findGroupAiProfileInfo(correction.getAiGroupId())
				: aiProfileService.findAiProfileInfo(authorId);
		return new CorrectionFindResponse.Corrector(null, aiProfile.name(),
				aiProfileService.aiProfileImageUrl(aiProfile.imagePath()), true);
	}

	private List<CorrectionFindResponse.Item> toItems(Correction correction) {
		return correction.getItems().stream()
				.sorted(Comparator.comparingInt(item -> item.getSentence().getSentenceIndex()))
				.map(this::toItem)
				.toList();
	}

	private CorrectionFindResponse.Item toItem(CorrectionItem item) {
		DiarySentence sentence = item.getSentence();
		return new CorrectionFindResponse.Item(
				sentence.getId(),
				sentence.getSentenceIndex(),
				sentence.getContent(),
				item.isChanged(),
				item.getCorrectedContent(),
				item.getReason()
		);
	}

	private DiaryAuthorResponse toAuthor(Long authorId) {
		Profile profile = profileService.findAllProfileById(List.of(authorId)).get(authorId);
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

	private String excerpt(String content) {
		return content.length() <= EXCERPT_LENGTH ? content : content.substring(0, EXCERPT_LENGTH);
	}

	private AiCorrectionTarget toAiCorrectionTarget(CorrectionRequest request) {
		Diary diary = request.getDiary();
		List<AiCorrectionTarget.Sentence> sentences = diary.getSentences().stream()
				.sorted(Comparator.comparingInt(DiarySentence::getSentenceIndex))
				.map(sentence -> new AiCorrectionTarget.Sentence(sentence.getId(), sentence.getContent()))
				.toList();
		return new AiCorrectionTarget(request.getId(), diary.getId(), diary.getUser().getId(), diary.getTitle(),
				sentences, diary.findOnlyGroupId().orElse(null));
	}

	private String cut(String value, int maxLength) {
		if (value == null) {
			return null;
		}
		String stripped = value.strip();
		return stripped.length() > maxLength ? stripped.substring(0, maxLength) : stripped;
	}

	private String blankToNull(String value) {
		return value == null || value.isBlank() ? null : value.strip();
	}

}
