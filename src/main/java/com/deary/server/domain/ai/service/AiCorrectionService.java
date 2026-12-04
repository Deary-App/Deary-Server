package com.deary.server.domain.ai.service;

import com.deary.server.domain.ai.client.AiCorrectionClient;
import com.deary.server.domain.ai.client.AiCorrectionException;
import com.deary.server.domain.ai.client.AiCorrectionInput;
import com.deary.server.domain.ai.client.AiCorrectionProperties;
import com.deary.server.domain.ai.client.AiCorrectionResult;
import com.deary.server.domain.ai.dto.response.AiCorrectionQuotaFindResponse;
import com.deary.server.domain.ai.entity.AiProfileInfo;
import com.deary.server.domain.ai.exception.AiErrorCode;
import com.deary.server.domain.correction.service.AiCorrectionDraft;
import com.deary.server.domain.correction.service.AiCorrectionTarget;
import com.deary.server.domain.correction.service.CorrectionService;
import com.deary.server.domain.profile.entity.Profile;
import com.deary.server.domain.profile.service.ProfileService;
import com.deary.server.domain.push.service.PushTokenService;
import com.deary.server.global.exception.CustomException;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Service;

/**
 * 예약 시각이 지난 교정 요청을 AI가 교정한다. 맡기·저장은 각각 짧은 트랜잭션으로 하고, AI 호출 중에는 트랜잭션을 잡지 않는다.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AiCorrectionService {

	private final AiCorrectionClient aiCorrectionClient;
	private final AiCorrectionProperties properties;
	private final CorrectionService correctionService;
	private final AiProfileService aiProfileService;
	private final ProfileService profileService;
	private final PushTokenService pushTokenService;
	private final AiCorrectionUsageService aiCorrectionUsageService;

	/**
	 * AI에게 바로 받기. 하루 횟수 안에서 AI가 바로 맡고, 커밋된 뒤 따로 교정한다(correctRequested).
	 */
	public void requestAiCorrection(Long userId, Long diaryId) {
		if (!aiCorrectionClient.configured()) {
			throw new CustomException(AiErrorCode.AI_CORRECTION_UNAVAILABLE);
		}
		correctionService.handleAiCorrectionRequest(userId, diaryId, properties.processingTimeout());
	}

	/**
	 * 나만 보기 기록을 AI가 바로 교정하게 한다. AI 교정 설정과 상관없이(나만 보기를 고르는 순간 동의) 하루 횟수 안에서만 한다.
	 * AI 키가 없거나 횟수를 다 쓰면 교정 없이 저장되고 false를 돌려준다.
	 */
	public boolean registerPrivateAiCorrection(Long userId, Long diaryId) {
		if (!aiCorrectionClient.configured()) {
			return false;
		}
		return correctionService.registerPrivateAiCorrection(userId, diaryId, properties.processingTimeout());
	}

	public AiCorrectionQuotaFindResponse findTodayQuota(Long userId) {
		return new AiCorrectionQuotaFindResponse(aiCorrectionUsageService.isDailyLimitReached(userId));
	}

	/**
	 * 이미 AI가 맡아 둔 요청을 교정한다. 서버가 그사이 멈추면 맡은 시간이 지난 뒤 스케줄러가 다시 처리한다.
	 */
	public void correctRequested(Long requestId) {
		correctionService.findAiClaimedTarget(requestId).ifPresent(this::correct);
	}

	public void correctAllDue() {
		if (!aiCorrectionClient.configured()) {
			return;
		}
		correctionService.findAllAiDueRequestId(Instant.now(), properties.batchSize())
				.forEach(this::startAndCorrect);
	}

	private void startAndCorrect(Long requestId) {
		try {
			correctionService.startAiCorrection(requestId, Instant.now(), properties.processingTimeout())
					.ifPresent(this::correct);
		} catch (ObjectOptimisticLockingFailureException exception) {
			// 같은 순간 다른 사람(또는 다른 서버)이 먼저 맡았다.
		}
	}

	private void correct(AiCorrectionTarget target) {
		Long requestId = target.requestId();
		Long authorId = target.authorId();
		try {
			// 그룹 하나에만 공개한 기록은 그룹 AI, 나머지는 작성자의 AI로 교정한다.
			AiProfileInfo aiProfile = target.groupId() != null
					? aiProfileService.findGroupAiProfileInfo(target.groupId())
					: aiProfileService.findAiProfileInfo(authorId);
			AiCorrectionResult result = call(requestId, toInput(target, aiProfile));
			boolean saved = correctionService.completeAiCorrection(requestId, toDraft(target, result), aiProfile,
					target.groupId());
			log.info("AI 교정 {} requestId={} diaryId={}", saved ? "완료" : "버림(이미 교정됨)", requestId,
					target.diaryId());
		} catch (RuntimeException exception) {
			log.warn("AI 교정 실패 requestId={} diaryId={} error={} message={}", requestId, target.diaryId(),
					exception.getClass().getSimpleName(),
					exception instanceof AiCorrectionException ? exception.getMessage() : "-");
			fail(requestId, authorId);
		}
	}

	/**
	 * 공급자가 응답을 돌려줬으면(응답을 쓸 수 없어도) 호출 수에 센다. 연결·HTTP 오류는 세지 않는다.
	 */
	private AiCorrectionResult call(Long requestId, AiCorrectionInput input) {
		AiCorrectionResult result;
		try {
			result = aiCorrectionClient.correct(input);
		} catch (AiCorrectionException exception) {
			if (exception.isResponseReceived()) {
				aiCorrectionUsageService.modifyAiCorrectionCallCount(requestId);
			}
			throw exception;
		}
		aiCorrectionUsageService.modifyAiCorrectionCallCount(requestId);
		return result;
	}

	private void fail(Long requestId, Long authorId) {
		try {
			correctionService.failAiCorrection(requestId, properties.maxAttempts(), properties.retryDelay(),
					!pushTokenService.findAllPushToken(authorId).isEmpty());
		} catch (RuntimeException exception) {
			// 저장하지 못해도 AI가 맡아 둔 시간이 지나면 다시 처리 대상이 된다.
			log.warn("AI 교정 실패 처리 실패 requestId={} error={}", requestId, exception.getClass().getSimpleName());
		}
	}

	private AiCorrectionInput toInput(AiCorrectionTarget target, AiProfileInfo aiProfile) {
		Profile author = profileService.findProfile(target.authorId());
		return new AiCorrectionInput(
				target.title(),
				target.sentences().stream()
						.map(sentence -> new AiCorrectionInput.Sentence(sentence.id(), sentence.content()))
						.toList(),
				author.getLearningLanguage(),
				author.getNativeLanguage(),
				author.getLearningLevel(),
				aiProfile.name(),
				aiProfile.tone(),
				aiProfile.customTone()
		);
	}

	/**
	 * 모든 문장에 정확히 한 번씩 응답했는지 확인한다. 모국어로 쓴 기록이면 문장을 바꾸지 않고 코멘트만 남긴다.
	 */
	private AiCorrectionDraft toDraft(AiCorrectionTarget target, AiCorrectionResult result) {
		if (result.comment() == null || result.comment().isBlank()) {
			throw new AiCorrectionException("AI 응답에 코멘트가 없습니다.");
		}
		Map<Long, AiCorrectionResult.Item> answers = new HashMap<>();
		for (AiCorrectionResult.Item item : result.items()) {
			if (item.sentenceId() == null || answers.put(item.sentenceId(), item) != null) {
				throw new AiCorrectionException("AI 응답의 문장 번호가 맞지 않습니다.");
			}
		}
		if (!answers.keySet().equals(target.sentences().stream().map(AiCorrectionTarget.Sentence::id)
				.collect(Collectors.toSet()))) {
			throw new AiCorrectionException("AI 응답이 모든 문장에 답하지 않았습니다.");
		}
		List<AiCorrectionDraft.Item> items = target.sentences().stream()
				.map(sentence -> toDraftItem(answers.get(sentence.id()), sentence, result.writtenInNativeLanguage()))
				.toList();
		return new AiCorrectionDraft(result.comment(), items);
	}

	private AiCorrectionDraft.Item toDraftItem(AiCorrectionResult.Item answer, AiCorrectionTarget.Sentence sentence,
			boolean writtenInNativeLanguage) {
		boolean changed = !writtenInNativeLanguage && answer.changed()
				&& answer.correctedContent() != null && !answer.correctedContent().isBlank()
				&& !answer.correctedContent().strip().equals(sentence.content().strip());
		return new AiCorrectionDraft.Item(sentence.id(), changed,
				changed ? answer.correctedContent() : null);
	}

}
