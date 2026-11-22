package com.deary.server.domain.ai.service;

import com.deary.server.domain.ai.dto.request.AiCorrectionSettingModifyRequest;
import com.deary.server.domain.ai.dto.response.AiCorrectionSettingFindResponse;
import com.deary.server.domain.ai.entity.AiCorrectionSetting;
import com.deary.server.domain.ai.entity.AiWaitingTime;
import com.deary.server.domain.ai.repository.AiCorrectionSettingRepository;
import com.deary.server.domain.terms.entity.TermsType;
import com.deary.server.domain.terms.service.TermsService;
import com.deary.server.domain.user.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AiCorrectionSettingService {

	private final AiCorrectionSettingRepository aiCorrectionSettingRepository;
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
		setting.modifyWaitingTime(request.waitingTime());
		return new AiCorrectionSettingFindResponse(request.enabled(), request.waitingTime());
	}

	@Transactional(readOnly = true)
	public AiWaitingTime findWaitingTime(Long userId) {
		return aiCorrectionSettingRepository.findById(userId)
				.map(AiCorrectionSetting::getWaitingTime)
				.orElse(AiWaitingTime.DEFAULT);
	}

}
