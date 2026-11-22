package com.deary.server.domain.ai.service;

import com.deary.server.domain.ai.dto.request.AiCorrectionSettingModifyRequest;
import com.deary.server.domain.ai.dto.response.AiCorrectionSettingFindResponse;
import com.deary.server.domain.ai.entity.AiCorrectionSetting;
import com.deary.server.domain.ai.entity.AiWaitingTime;
import com.deary.server.domain.ai.repository.AiCorrectionSettingRepository;
import com.deary.server.domain.ai.event.AiNudgeEvent;
import com.deary.server.domain.correction.service.CorrectionService;
import com.deary.server.domain.push.service.PushTokenService;
import com.deary.server.domain.terms.entity.TermsType;
import com.deary.server.domain.terms.service.TermsService;
import com.deary.server.domain.user.entity.User;
import com.deary.server.domain.user.service.UserService;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AiCorrectionSettingService {

	private final AiCorrectionSettingRepository aiCorrectionSettingRepository;
	private final CorrectionService correctionService;
	private final PushTokenService pushTokenService;
	private final ApplicationEventPublisher eventPublisher;
	private final TermsService termsService;
	private final UserService userService;

	@Transactional(readOnly = true)
	public AiCorrectionSettingFindResponse findAiCorrectionSetting(Long userId) {
		userService.findUser(userId);
		return new AiCorrectionSettingFindResponse(
				termsService.hasAgreedCurrentTerms(userId, TermsType.AI_CORRECTION),
				findWaitingTime(userId)
		);
	}

	/**
	 * 켜짐 여부가 바뀔 때만 AI 교정 약관 동의·철회를 한 줄 남기고, 기다리는 시간은 덮어쓴다.
	 * 끄면 예약된 AI 교정을 지우고, 기다리는 시간이 바뀌면 예약 시각을 다시 계산한다.
	 * 새로 켜면 앞으로 쓸 기록부터 예약하고, 이미 쓴 기록은 "AI에게 바로 받기"로 받는다.
	 * 같은 사용자의 요청이 동시에 와도 설정 행을 잠가 하나씩 처리하고, 잠근 뒤 최신 동의 상태를 다시 읽어 판단한다.
	 */
	@Transactional
	public AiCorrectionSettingFindResponse modifyAiCorrectionSetting(Long userId, AiCorrectionSettingModifyRequest request) {
		userService.findUser(userId);
		aiCorrectionSettingRepository.saveAiCorrectionSettingIfAbsent(userId);
		AiCorrectionSetting setting = aiCorrectionSettingRepository.findAiCorrectionSettingForUpdate(userId)
				.orElseThrow(() -> new IllegalStateException("AI 교정 설정 행이 없습니다."));
		boolean enabled = termsService.hasAgreedCurrentTerms(userId, TermsType.AI_CORRECTION);
		if (enabled != request.enabled()) {
			termsService.registerConsent(userId, TermsType.AI_CORRECTION, request.enabled());
		}
		AiWaitingTime previousWaitingTime = setting.getWaitingTime();
		setting.modifyWaitingTime(request.waitingTime());
		if (!request.enabled()) {
			correctionService.modifyAllAiSchedule(userId, null);
		} else if (enabled && previousWaitingTime != request.waitingTime()) {
			correctionService.modifyAllAiSchedule(userId, request.waitingTime().getDuration());
		}
		return new AiCorrectionSettingFindResponse(request.enabled(), request.waitingTime());
	}

	/**
	 * AI 교정이 켜져 있으면 기다리는 시간을, 꺼져 있으면 빈 값을 돌려준다. 새 기록의 AI 교정 예약 시각을 정할 때 쓴다.
	 */
	@Transactional(readOnly = true)
	public Optional<Duration> findEnabledWaitingDuration(Long userId) {
		if (!termsService.hasAgreedCurrentTerms(userId, TermsType.AI_CORRECTION)) {
			return Optional.empty();
		}
		return Optional.of(findWaitingTime(userId).getDuration());
	}

	/**
	 * "교정이 아직 없어요" 알림을 보낼지 정하고, 보낸다면 보낸 시각을 남긴다. 사람당 한 번이고,
	 * AI 교정이 꺼져 있고 푸시 토큰이 하나라도 있을 때만 보낸다. 같은 사람을 동시에 처리하지 않도록 사용자 행을 잠근다.
	 */
	@Transactional
	public boolean handleNudge(Long userId, Long diaryId) {
		User user = userService.findUserForUpdate(userId);
		if (termsService.hasAgreedCurrentTerms(userId, TermsType.AI_CORRECTION)
				|| pushTokenService.findAllPushToken(userId).isEmpty()) {
			return false;
		}
		AiCorrectionSetting setting = aiCorrectionSettingRepository.findById(userId)
				.orElseGet(() -> aiCorrectionSettingRepository.save(AiCorrectionSetting.create(user, AiWaitingTime.DEFAULT)));
		if (setting.isNudgeSent()) {
			return false;
		}
		setting.markNudgeSent(Instant.now());
		eventPublisher.publishEvent(new AiNudgeEvent(userId, diaryId));
		return true;
	}

	@Transactional(readOnly = true)
	public AiWaitingTime findWaitingTime(Long userId) {
		return aiCorrectionSettingRepository.findById(userId)
				.map(AiCorrectionSetting::getWaitingTime)
				.orElse(AiWaitingTime.DEFAULT);
	}

}
