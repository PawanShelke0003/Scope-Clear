package com.scopeclear.llm;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.scopeclear.config.Settings;
import com.scopeclear.model.Field;
import com.scopeclear.model.Item;
import com.scopeclear.model.Label;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Component
public class GeminiLlmClient implements LlmClient {

	private static final String API_KEY_HEADER = "x-goog-api-key";
	private static final String CONTENT_TYPE_HEADER = "Content-Type";
	private static final String JSON_MEDIA_TYPE = "application/json";
	private static final int HTTP_OK = 200;
	private static final int HTTP_SERVICE_UNAVAILABLE = 503;
	private static final int MAX_ATTEMPTS = 2;
	private static final long RETRY_DELAY_MS = 350L;

	private final Settings settings;
	private final ObjectMapper objectMapper;
	private final HttpClient httpClient;

	@Autowired
	public GeminiLlmClient(Settings settings, ObjectMapper objectMapper) {
		this(
				settings,
				objectMapper,
				HttpClient.newBuilder()
						.connectTimeout(Duration.ofSeconds(Math.max(1, settings.getLlmTimeoutSeconds())))
						.build()
		);
	}

	GeminiLlmClient(Settings settings, ObjectMapper objectMapper, HttpClient httpClient) {
		this.settings = settings;
		this.objectMapper = objectMapper;
		this.httpClient = httpClient;
	}

	@Override
	public List<Item> extract(String prompt) {
		String apiKey = settings.getGemini().getApiKey();
		String model = settings.getGemini().getModel();
		if (apiKey.isBlank() || model.isBlank()) {
			throw new IllegalStateException("GEMINI_API_KEY and GEMINI_MODEL must be configured.");
		}

		URI endpoint = buildEndpoint(settings.getGemini().getBaseUrl(), model);
		String requestBody = serializeRequestBody(prompt);
		HttpRequest request = HttpRequest.newBuilder(endpoint)
				.timeout(Duration.ofSeconds(Math.max(1, settings.getLlmTimeoutSeconds())))
				.header(CONTENT_TYPE_HEADER, JSON_MEDIA_TYPE)
				.header(API_KEY_HEADER, apiKey)
				.POST(HttpRequest.BodyPublishers.ofString(requestBody))
				.build();

		HttpResponse<String> response = sendWithRetryOn503(request);
		if (response.statusCode() != HTTP_OK) {
			throw new IllegalStateException("Gemini API returned status " + response.statusCode());
		}

		return parseGeminiResponse(response.body());
	}

	private HttpResponse<String> sendWithRetryOn503(HttpRequest request) {
		HttpResponse<String> response = sendRequest(request);
		for (int attempt = 1; attempt < MAX_ATTEMPTS && response.statusCode() == HTTP_SERVICE_UNAVAILABLE; attempt++) {
			pauseBeforeRetry();
			response = sendRequest(request);
		}
		return response;
	}

	private void pauseBeforeRetry() {
		try {
			Thread.sleep(RETRY_DELAY_MS);
		} catch (InterruptedException ex) {
			Thread.currentThread().interrupt();
			throw new IllegalStateException("Interrupted while retrying Gemini API.", ex);
		}
	}

	List<Item> parseGeminiResponse(String responseBody) {
		try {
			JsonNode root = objectMapper.readTree(responseBody);
			String modelText = root.path("candidates")
					.path(0)
					.path("content")
					.path("parts")
					.path(0)
					.path("text")
					.asText(null);
			if (modelText == null || modelText.isBlank()) {
				throw new IllegalStateException("Gemini response missing text payload.");
			}
			String cleanedJson = stripCodeFence(modelText);
			JsonNode itemsArray = objectMapper.readTree(cleanedJson);
			if (!itemsArray.isArray()) {
				throw new IllegalStateException("Gemini JSON output must be an array.");
			}
			return toItems(itemsArray);
		} catch (JsonProcessingException ex) {
			throw new IllegalStateException("Invalid JSON from Gemini API.", ex);
		}
	}

	private List<Item> toItems(JsonNode itemsArray) {
		List<Item> items = new ArrayList<>();
		for (JsonNode node : itemsArray) {
			if (!node.isObject()) {
				continue;
			}
			Field field = parseEnum(Field.class, node.path("field").asText(null));
			Label label = parseEnum(Label.class, node.path("label").asText(null));
			String quote = node.path("quote").asText(null);
			if (field != null && label != null && label != Label.MISSING && quote != null && !quote.isBlank()) {
				items.add(new Item(field, label, quote));
			}
		}
		return List.copyOf(items);
	}

	private <E extends Enum<E>> E parseEnum(Class<E> enumType, String raw) {
		if (raw == null || raw.isBlank()) {
			return null;
		}
		try {
			return Enum.valueOf(enumType, raw.trim().toUpperCase(Locale.ROOT));
		} catch (IllegalArgumentException ex) {
			return null;
		}
	}

	private String stripCodeFence(String text) {
		String trimmed = text.trim();
		if (trimmed.startsWith("```") && trimmed.endsWith("```")) {
			int firstNewline = trimmed.indexOf('\n');
			int lastFence = trimmed.lastIndexOf("```");
			if (firstNewline != -1 && lastFence > firstNewline) {
				return trimmed.substring(firstNewline + 1, lastFence).trim();
			}
		}
		return trimmed;
	}

	private URI buildEndpoint(String baseUrl, String model) {
		String normalizedBase = baseUrl.endsWith("/") ? baseUrl : baseUrl + "/";
		String encodedModel = URLEncoder.encode(model, StandardCharsets.UTF_8);
		return URI.create(normalizedBase + encodedModel + ":generateContent");
	}

	private String serializeRequestBody(String prompt) {
		try {
			Map<String, Object> payload = Map.of(
					"contents", List.of(Map.of(
							"role", "user",
							"parts", List.of(Map.of("text", prompt))
					)),
					"generationConfig", Map.of(
							"responseMimeType", JSON_MEDIA_TYPE,
							"temperature", 0.0
					)
			);
			return objectMapper.writeValueAsString(payload);
		} catch (JsonProcessingException ex) {
			throw new IllegalStateException("Failed to serialize Gemini request.", ex);
		}
	}

	private HttpResponse<String> sendRequest(HttpRequest request) {
		try {
			return httpClient.send(request, HttpResponse.BodyHandlers.ofString());
		} catch (InterruptedException ex) {
			Thread.currentThread().interrupt();
			throw new IllegalStateException("Interrupted while calling Gemini API.", ex);
		} catch (IOException ex) {
			throw new IllegalStateException("Failed to reach Gemini API.", ex);
		}
	}
}
