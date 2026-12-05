package com.deary.server.domain.ai.client;

import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * 설정한 공급자(Anthropic·OpenAI·Gemini)에 일기 교정을 요청하고, 공급자와 상관없이 같은 형식의 결과로 바꾼다.
 * 공급자를 바꾸려면 환경변수(AI_CORRECTION_PROVIDER, AI_CORRECTION_API_KEY, AI_CORRECTION_MODEL)만 바꾼다.
 */
@Component
@EnableConfigurationProperties(AiCorrectionProperties.class)
public class AiCorrectionClient {

	private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(5);
	private static final Duration READ_TIMEOUT = Duration.ofSeconds(120);
	private static final String ANTHROPIC_VERSION = "2026-10-21";
	private static final String ANTHROPIC_FALLBACK_BETA = "server-side-fallback-2026-07-01";
	// 서버 쪽 대체 모델(fallbacks)을 받는 모델. 다른 모델에 보내면 400이라 이 모델에만 붙인다.
	private static final Set<String> ANTHROPIC_FALLBACK_MODELS = Set.of(
			"claude-fable-5-2", "claude-fable-5-1", "claude-opus-5-5", "claude-opus-5", "claude-sonnet-5-5");

	private final AiCorrectionProperties properties;
	private final ObjectMapper objectMapper;
	private final RestClient restClient;

	public AiCorrectionClient(AiCorrectionProperties properties, ObjectMapper objectMapper) {
		this.properties = properties;
		this.objectMapper = objectMapper;
		SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
		requestFactory.setConnectTimeout(CONNECT_TIMEOUT);
		requestFactory.setReadTimeout(READ_TIMEOUT);
		this.restClient = RestClient.builder().requestFactory(requestFactory).build();
	}

	public boolean configured() {
		return properties.configured();
	}

	public AiCorrectionResult correct(AiCorrectionInput input) {
		if (!configured()) {
			throw AiCorrectionException.beforeResponse("AI 교정 설정이 없습니다.", null);
		}
		String system = AiCorrectionPrompt.system(input);
		String user = toJson(AiCorrectionPrompt.userContent(input));
		try {
			return parse(generateJson(properties.resolvedModel(), system, user, "diary_correction",
					AiCorrectionPrompt.OUTPUT_SCHEMA, properties.maxOutputTokens()));
		} catch (RestClientException exception) {
			throw AiCorrectionException.beforeResponse("AI 교정 요청 실패: " + exception.getClass().getSimpleName(),
					exception);
		}
	}

	/**
	 * AI 교정과 같은 공급자·키로 JSON 응답을 받는다. 모델이 비어 있으면 AI 교정 모델을 쓴다.
	 * 자동 검수의 AI 재판단처럼 교정 밖에서도 쓴다. 응답이 끝나지 않으면 AiCorrectionException을 던진다.
	 */
	public String generateJson(String model, String system, String user, String schemaName,
			Map<String, Object> schema, int maxOutputTokens) {
		if (!configured()) {
			throw AiCorrectionException.beforeResponse("AI 설정이 없습니다.", null);
		}
		String resolvedModel = model == null || model.isBlank() ? properties.resolvedModel() : model;
		return switch (properties.provider()) {
			case ANTHROPIC -> callAnthropic(resolvedModel, system, user, schema, maxOutputTokens);
			case OPENAI -> callOpenAi(resolvedModel, system, user, schemaName, schema, maxOutputTokens);
			case GEMINI -> callGemini(resolvedModel, system, user, maxOutputTokens);
		};
	}

	private String callAnthropic(String model, String system, String user, Map<String, Object> schema,
			int maxOutputTokens) {
		Map<String, Object> body = new HashMap<>(Map.of(
				"model", model,
				"max_tokens", maxOutputTokens,
				"system", system,
				"messages", List.of(Map.of("role", "user", "content", user)),
				"output_config", Map.of("format", Map.of("type", "json_schema", "schema", schema))
		));
		RestClient.RequestBodySpec request = restClient.post()
				.uri(properties.resolvedBaseUrl() + "/v1/messages")
				.contentType(MediaType.APPLICATION_JSON)
				.header("x-api-key", properties.apiKey())
				.header("anthropic-version", ANTHROPIC_VERSION);
		if (ANTHROPIC_FALLBACK_MODELS.contains(model)) {
			body.put("fallbacks", "default");
			request = request.header("anthropic-beta", ANTHROPIC_FALLBACK_BETA);
		}
		JsonNode response = readTree(request.body(body).retrieve().body(String.class));
		String stopReason = response.path("stop_reason").asString("");
		if (!"end_turn".equals(stopReason)) {
			throw new AiCorrectionException("AI 응답이 끝나지 않았습니다. stop_reason=" + stopReason);
		}
		StringBuilder text = new StringBuilder();
		response.path("content").forEach(block -> {
			if ("text".equals(block.path("type").asString(""))) {
				text.append(block.path("text").asString(""));
			}
		});
		return text.toString();
	}

	private String callOpenAi(String model, String system, String user, String schemaName,
			Map<String, Object> schema, int maxOutputTokens) {
		Map<String, Object> body = Map.of(
				"model", model,
				"messages", List.of(
						Map.of("role", "system", "content", system),
						Map.of("role", "user", "content", user)),
				"max_completion_tokens", maxOutputTokens,
				"response_format", Map.of(
						"type", "json_schema",
						"json_schema", Map.of("name", schemaName, "strict", true, "schema", schema))
		);
		JsonNode response = readTree(restClient.post()
				.uri(properties.resolvedBaseUrl() + "/chat/completions")
				.contentType(MediaType.APPLICATION_JSON)
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + properties.apiKey())
				.body(body)
				.retrieve()
				.body(String.class));
		JsonNode choice = response.path("choices").path(0);
		String finishReason = choice.path("finish_reason").asString("");
		if (!"stop".equals(finishReason) || choice.path("message").path("refusal").isString()) {
			throw new AiCorrectionException("AI 응답이 끝나지 않았습니다. finish_reason=" + finishReason);
		}
		return choice.path("message").path("content").asString("");
	}

	private String callGemini(String model, String system, String user, int maxOutputTokens) {
		Map<String, Object> body = Map.of(
				"systemInstruction", Map.of("parts", List.of(Map.of("text", system))),
				"contents", List.of(Map.of("role", "user", "parts", List.of(Map.of("text", user)))),
				"generationConfig", Map.of("responseMimeType", "application/json",
						"maxOutputTokens", maxOutputTokens)
		);
		JsonNode response = readTree(restClient.post()
				.uri(properties.resolvedBaseUrl() + "/models/" + model + ":generateContent")
				.contentType(MediaType.APPLICATION_JSON)
				.header("x-goog-api-key", properties.apiKey())
				.body(body)
				.retrieve()
				.body(String.class));
		JsonNode candidate = response.path("candidates").path(0);
		String finishReason = candidate.path("finishReason").asString("");
		if (!"STOP".equals(finishReason)) {
			throw new AiCorrectionException("AI 응답이 끝나지 않았습니다. finishReason=" + finishReason);
		}
		StringBuilder text = new StringBuilder();
		candidate.path("content").path("parts").forEach(part -> text.append(part.path("text").asString("")));
		return text.toString();
	}

	private AiCorrectionResult parse(String text) {
		JsonNode root = readTree(text);
		if (!root.path("items").isArray() || !root.path("comment").isString()) {
			throw new AiCorrectionException("AI 응답 형식이 맞지 않습니다.");
		}
		List<AiCorrectionResult.Item> items = new ArrayList<>();
		root.path("items").forEach(item -> items.add(new AiCorrectionResult.Item(
				item.path("sentenceId").canConvertToLong() ? item.path("sentenceId").asLong() : null,
				item.path("changed").asBoolean(false),
				textOrNull(item.path("correctedContent")))));
		return new AiCorrectionResult(root.path("writtenInNativeLanguage").asBoolean(false),
				root.path("comment").asString(), items);
	}

	private String textOrNull(JsonNode node) {
		return node.isString() ? node.asString() : null;
	}

	private JsonNode readTree(String json) {
		try {
			return objectMapper.readTree(Objects.requireNonNullElse(json, ""));
		} catch (JacksonException exception) {
			throw new AiCorrectionException("AI 응답을 읽지 못했습니다.", exception);
		}
	}

	private String toJson(Object value) {
		try {
			return objectMapper.writeValueAsString(value);
		} catch (JacksonException exception) {
			throw AiCorrectionException.beforeResponse("AI 요청을 만들지 못했습니다.", exception);
		}
	}

}
