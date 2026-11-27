package com.deary.server.domain.ai.service;

/**
 * AI 교정을 시작하려 할 때 하루 사용량을 확인한 결과.
 */
public enum AiCorrectionUsageResult {

	/** 사용 기록을 남기고 AI 교정을 시작해도 된다. */
	REGISTERED,
	/** 작성자의 하루 AI 교정 횟수를 다 썼다. */
	USER_LIMIT_EXCEEDED,
	/** 서비스 전체의 하루 AI 호출 수를 다 썼다. */
	SERVICE_LIMIT_EXCEEDED;

	public boolean isRegistered() {
		return this == REGISTERED;
	}

}
