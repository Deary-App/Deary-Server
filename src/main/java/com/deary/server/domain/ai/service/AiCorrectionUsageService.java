package com.deary.server.domain.ai.service;

import com.deary.server.domain.ai.client.AiCorrectionProperties;
import com.deary.server.domain.ai.entity.AiCorrectionUsage;
import com.deary.server.domain.ai.repository.AiCorrectionUsageRepository;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * AI 교정 하루 사용량. 바로 받기·나만 보기 자동 교정·예약 교정을 모두 작성자의 하루 횟수 하나로 세고,
 * 서비스 전체의 하루 AI 호출 수에도 상한을 둔다. 하루는 한국시간 기준이다.
 * 같은 사용자의 동시 요청은 호출하는 쪽에서 사용자 행을 잠가 한 번에 하나씩 센다.
 */
@Service
@RequiredArgsConstructor
public class AiCorrectionUsageService {

	private static final ZoneId SERVICE_ZONE = ZoneId.of("Asia/Seoul");

	private final AiCorrectionUsageRepository aiCorrectionUsageRepository;
	private final AiCorrectionProperties properties;

	/**
	 * 사용자가 새로 요청한 AI 교정(AI에게 바로 받기, 나만 보기 자동 교정)의 사용 기록을 남긴다.
	 * 같은 요청에서 다시 시도 중이던 AI 교정이 있으면 끝내고 새로 센다.
	 */
	@Transactional
	public AiCorrectionUsageResult registerAiCorrectionUsage(Long userId, Long correctionRequestId) {
		aiCorrectionUsageRepository
				.findFirstAiCorrectionUsageByCorrectionRequestIdAndEndedAtIsNullOrderByIdDesc(correctionRequestId)
				.ifPresent(usage -> usage.end(Instant.now()));
		return registerNewUsage(userId, correctionRequestId);
	}

	/**
	 * 예약 시각이 지나 AI가 맡는 교정의 사용 기록을 남긴다. 실패 후 다시 시도하는 중이면 이미 센 기록을 그대로 쓴다.
	 */
	@Transactional
	public AiCorrectionUsageResult registerScheduledAiCorrectionUsage(Long userId, Long correctionRequestId) {
		LocalDate today = today();
		if (isServiceLimitReached(today)) {
			return AiCorrectionUsageResult.SERVICE_LIMIT_EXCEEDED;
		}
		if (aiCorrectionUsageRepository
				.findFirstAiCorrectionUsageByCorrectionRequestIdAndEndedAtIsNullOrderByIdDesc(correctionRequestId)
				.isPresent()) {
			return AiCorrectionUsageResult.REGISTERED;
		}
		return registerNewUsage(userId, correctionRequestId);
	}

	/**
	 * 공급자가 응답을 돌려준 AI 호출을 센다(응답을 쓸 수 없어도 센다). 연결·HTTP 오류는 세지 않는다.
	 */
	@Transactional
	public void modifyAiCorrectionCallCount(Long correctionRequestId) {
		aiCorrectionUsageRepository
				.findFirstAiCorrectionUsageByCorrectionRequestIdAndEndedAtIsNullOrderByIdDesc(correctionRequestId)
				.ifPresent(AiCorrectionUsage::recordCall);
	}

	/**
	 * AI 교정이 끝났다(성공, 결과 버림, 다시 시도까지 모두 실패). 한 번도 응답을 받지 못했으면 하루 횟수에서 빠진다.
	 */
	@Transactional
	public void modifyAiCorrectionUsageEnded(Long correctionRequestId) {
		aiCorrectionUsageRepository
				.findFirstAiCorrectionUsageByCorrectionRequestIdAndEndedAtIsNullOrderByIdDesc(correctionRequestId)
				.ifPresent(usage -> usage.end(Instant.now()));
	}

	@Transactional(readOnly = true)
	public boolean isDailyLimitReached(Long userId) {
		return aiCorrectionUsageRepository.countChargedAiCorrectionUsage(userId, today()) >= properties.dailyLimit();
	}

	/**
	 * 다음 날(한국시간) 0시. 하루 상한에 걸린 예약 교정을 이 시각으로 미룬다.
	 */
	public Instant findNextDayStart() {
		return today().plusDays(1).atStartOfDay(SERVICE_ZONE).toInstant();
	}

	private AiCorrectionUsageResult registerNewUsage(Long userId, Long correctionRequestId) {
		LocalDate today = today();
		if (isServiceLimitReached(today)) {
			return AiCorrectionUsageResult.SERVICE_LIMIT_EXCEEDED;
		}
		if (aiCorrectionUsageRepository.countChargedAiCorrectionUsage(userId, today) >= properties.dailyLimit()) {
			return AiCorrectionUsageResult.USER_LIMIT_EXCEEDED;
		}
		aiCorrectionUsageRepository.save(AiCorrectionUsage.start(userId, correctionRequestId, today));
		return AiCorrectionUsageResult.REGISTERED;
	}

	private boolean isServiceLimitReached(LocalDate today) {
		return aiCorrectionUsageRepository.sumAiCorrectionCallCountByUsageDate(today)
				>= properties.serviceDailyCallLimit();
	}

	private LocalDate today() {
		return LocalDate.now(SERVICE_ZONE);
	}

}
