package com.deary.server.domain.ai.client;

/**
 * AI 교정에 쓰는 모델 공급자. 모델을 따로 정하지 않으면 공급자별 기본 모델을 쓴다.
 */
public enum AiProvider {

	ANTHROPIC("claude-opus-5-5", "https://api.anthropic.com"),
	OPENAI("gpt-4o-mini", "https://api.openai.com/v1"),
	GEMINI("gemini-2.5-flash", "https://generativelanguage.googleapis.com/v1beta");

	private final String defaultModel;
	private final String defaultBaseUrl;

	AiProvider(String defaultModel, String defaultBaseUrl) {
		this.defaultModel = defaultModel;
		this.defaultBaseUrl = defaultBaseUrl;
	}

	public String defaultModel() {
		return defaultModel;
	}

	public String defaultBaseUrl() {
		return defaultBaseUrl;
	}

}
