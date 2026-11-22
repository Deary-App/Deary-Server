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
	 */
	@Transactional
	public AiCorrectionSettingFindResponse modifyAiCorrectionSetting(Long userId, AiCorrectionSettingModifyRequest request) {
		boolean enabled = termsService.hasAgreedCurrentTerms(userId, TermsType.AI_CORRECTION);
		if (enabled != request.enabled()) {
			termsService.registerConsent(userId, TermsType.AI_CORRECTION, request.enabled());
		}
		aiCorrectionSettingRepository.findById(userId)
				.ifPresentOrElse(
						setting -> setting.modifyWaitingTime(request.waitingTime()),
						() -> aiCorrectionSettingRepository.save(
								AiCorrectionSetting.create(userService.findUser(userId), request.waitingTime()))
				);
		return new AiCorrectionSettingFindResponse(request.enabled(), request.waitingTime());
	}

	@Transactional(readOnly = true)
	public AiWaitingTime findWaitingTime(Long userId) {
		return aiCorrectionSettingRepository.findById(userId)
				.map(AiCorrectionSetting::getWaitingTime)
				.orElse(AiWaitingTime.DEFAULT);
	}

}
