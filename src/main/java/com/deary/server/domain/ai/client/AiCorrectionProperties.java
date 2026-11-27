package com.deary.server.domain.ai.client;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * AI 교정 설정. 공급자나 API 키가 비어 있으면 AI 교정을 하지 않고, 예약된 요청은 설정이 들어올 때까지 기다린다.
 *
 * @param provider 공급자 (ANTHROPIC, OPENAI, GEMINI)
 * @param model 모델 ID. 비우면 공급자 기본 모델
 * @param baseUrl API 주소. 비우면 공급자 기본 주소
 * @param maxAttempts 실패하면 다시 시도하는 최대 횟수(첫 시도 포함). 다 쓰면 사람 교정을 기다리는 상태로 돌린다
 * @param retryDelay 실패 후 다시 시도하기까지 기다리는 시간
 * @param processingTimeout AI가 교정을 맡아 두는 시간. 이 시간 동안 사람에게는 "교정 중"으로 보인다
 * @param batchSize 스케줄러 한 번에 처리하는 요청 수
 * @param dailyLimit 사람마다 하루에 받을 수 있는 AI 교정 수(나만 보기 자동 교정 + AI에게 바로 받기 + 예약 교정).
 *        다시 시도까지 한 번으로 세고, 응답을 쓸 수 없어 실패해도 센다. 공급자가 한 번도 응답하지 않은 API 오류만 세지 않는다
 * @param serviceDailyCallLimit 서비스 전체에서 하루에 공급자를 부르는 최대 횟수. 넘으면 그날은 AI 교정을 하지 않는다
 * @param maxOutputTokens AI 교정 한 번의 최대 출력 토큰
 */
@ConfigurationProperties(prefix = "ai.correction")
public record AiCorrectionProperties(
		AiProvider provider,
		String apiKey,
		String model,
		String baseUrl,
		int maxAttempts,
		Duration retryDelay,
		Duration processingTimeout,
		int batchSize,
		int dailyLimit,
		int serviceDailyCallLimit,
		int maxOutputTokens
) {

	public boolean configured() {
		return provider != null && apiKey != null && !apiKey.isBlank();
	}

	public String resolvedModel() {
		return model == null || model.isBlank() ? provider.defaultModel() : model;
	}

	public String resolvedBaseUrl() {
		String url = baseUrl == null || baseUrl.isBlank() ? provider.defaultBaseUrl() : baseUrl;
		return url.endsWith("/") ? url.substring(0, url.length() - 1) : url;
	}

}
