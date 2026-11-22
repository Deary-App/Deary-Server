package com.deary.server.domain.ai.service;

import com.deary.server.domain.ai.client.AiCorrectionClient;
import com.deary.server.domain.ai.client.AiCorrectionException;
import com.deary.server.domain.ai.client.AiCorrectionInput;
import com.deary.server.domain.ai.client.AiCorrectionProperties;
import com.deary.server.domain.ai.client.AiCorrectionResult;
import com.deary.server.domain.ai.entity.AiProfileInfo;
import com.deary.server.domain.correction.service.AiCorrectionDraft;
import com.deary.server.domain.correction.service.AiCorrectionTarget;
import com.deary.server.domain.correction.service.CorrectionService;
import com.deary.server.domain.profile.entity.Profile;
import com.deary.server.domain.profile.service.ProfileService;
import com.deary.server.domain.push.service.PushTokenService;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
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

	public void correctAllDue() {
		if (!aiCorrectionClient.configured()) {
			return;
		}
		correctionService.findAllAiDueRequestId(Instant.now(), properties.batchSize())
				.forEach(this::correct);
	}

	private void correct(Long requestId) {
		Optional<AiCorrectionTarget> target;
		try {
			target = correctionService.startAiCorrection(requestId, Instant.now(), properties.processingTimeout());
		} catch (ObjectOptimisticLockingFailureException exception) {
			// 같은 순간 다른 사람(또는 다른 서버)이 먼저 맡았다.
			return;
		}
		if (target.isEmpty()) {
			return;
		}
		Long authorId = target.get().authorId();
		try {
			AiProfileInfo aiProfile = aiProfileService.findAiProfileInfo(authorId);
			AiCorrectionResult result = aiCorrectionClient.correct(toInput(target.get(), aiProfile));
			boolean saved = correctionService.completeAiCorrection(requestId, toDraft(target.get(), result), aiProfile.name());
			log.info("AI 교정 {} requestId={} diaryId={}", saved ? "완료" : "버림(이미 교정됨)", requestId,
					target.get().diaryId());
		} catch (RuntimeException exception) {
			log.warn("AI 교정 실패 requestId={} diaryId={} error={} message={}", requestId, target.get().diaryId(),
					exception.getClass().getSimpleName(),
					exception instanceof AiCorrectionException ? exception.getMessage() : "-");
			fail(requestId, authorId);
		}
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
				changed ? answer.correctedContent() : null,
				changed ? answer.reason() : null);
	}

}
