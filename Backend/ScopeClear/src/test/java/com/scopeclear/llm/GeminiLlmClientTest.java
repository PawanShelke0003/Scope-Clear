package com.scopeclear.llm;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.scopeclear.config.Settings;
import com.scopeclear.model.Field;
import com.scopeclear.model.Item;
import com.scopeclear.model.Label;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class GeminiLlmClientTest {

	private final ObjectMapper objectMapper = new ObjectMapper();

	private Settings configuredSettings() {
		Settings settings = new Settings();
		settings.getGemini().setApiKey("test-key");
		settings.getGemini().setModel("gemini-test-model");
		return settings;
	}

	@Test
	void failsWhenApiKeyOrModelMissing() {
		Settings settings = new Settings();
		GeminiLlmClient client = new GeminiLlmClient(settings, objectMapper);

		assertThatThrownBy(() -> client.extract("prompt"))
				.isInstanceOf(IllegalStateException.class)
				.hasMessageContaining("GEMINI_API_KEY");
	}

	@Test
	@SuppressWarnings("unchecked")
	void extractSendsRequestAndParsesResponse() throws Exception {
		HttpClient httpClient = mock(HttpClient.class);
		HttpResponse<String> response = mock(HttpResponse.class);
		when(response.statusCode()).thenReturn(200);
		when(response.body()).thenReturn("""
				{
				  "candidates": [{
				    "content": {
				      "parts": [{
				        "text": "[{\\"field\\":\\"DELIVERABLE\\",\\"label\\":\\"CONFIRMED\\",\\"quote\\":\\"website\\"},{\\"field\\":\\"UNKNOWN\\",\\"label\\":\\"CONFIRMED\\",\\"quote\\":\\"ignored\\"},{\\"field\\":\\"DEADLINE\\",\\"label\\":\\"MISSING\\",\\"quote\\":\\"ignored\\"}]"
				      }]
				    }
				  }]
				}
				""");
		when(httpClient.send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class))).thenReturn(response);

		GeminiLlmClient client = new GeminiLlmClient(configuredSettings(), objectMapper, httpClient);

		List<Item> items = client.extract("prompt");

		assertThat(items).containsExactly(
				new Item(Field.DELIVERABLE, Label.CONFIRMED, "website")
		);
	}

	@Test
	@SuppressWarnings("unchecked")
	void extractThrowsOnNon200IoExceptionAndRestoresInterruptFlag() throws Exception {
		HttpClient httpClient = mock(HttpClient.class);
		HttpResponse<String> errorResponse = mock(HttpResponse.class);
		when(errorResponse.statusCode()).thenReturn(503);
		when(httpClient.send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class))).thenReturn(errorResponse);

		GeminiLlmClient client = new GeminiLlmClient(configuredSettings(), objectMapper, httpClient);
		assertThatThrownBy(() -> client.extract("prompt"))
				.isInstanceOf(IllegalStateException.class)
				.hasMessageContaining("503");
		verify(httpClient, times(2)).send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class));

		when(httpClient.send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class)))
				.thenThrow(new IOException("network down"));
		assertThatThrownBy(() -> client.extract("prompt"))
				.isInstanceOf(IllegalStateException.class)
				.hasMessageContaining("Failed to reach");

		when(httpClient.send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class)))
				.thenThrow(new InterruptedException("interrupted"));
		try {
			assertThatThrownBy(() -> client.extract("prompt"))
					.isInstanceOf(IllegalStateException.class)
					.hasMessageContaining("Interrupted");
			assertThat(Thread.currentThread().isInterrupted()).isTrue();
		} finally {
			Thread.interrupted();
		}
	}

	@Test
	@SuppressWarnings("unchecked")
	void extractRetriesOnceOn503AndSucceedsWhenSecondAttemptIs200() throws Exception {
		HttpClient httpClient = mock(HttpClient.class);
		HttpResponse<String> unavailable = mock(HttpResponse.class);
		when(unavailable.statusCode()).thenReturn(503);
		HttpResponse<String> ok = mock(HttpResponse.class);
		when(ok.statusCode()).thenReturn(200);
		when(ok.body()).thenReturn("""
				{
				  "candidates": [{
				    "content": {
				      "parts": [{
				        "text": "[{\\"field\\":\\"DELIVERABLE\\",\\"label\\":\\"CONFIRMED\\",\\"quote\\":\\"website\\"}]"
				      }]
				    }
				  }]
				}
				""");
		when(httpClient.send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class)))
				.thenReturn(unavailable, ok);

		GeminiLlmClient client = new GeminiLlmClient(configuredSettings(), objectMapper, httpClient);

		List<Item> items = client.extract("prompt");

		assertThat(items).containsExactly(new Item(Field.DELIVERABLE, Label.CONFIRMED, "website"));
		verify(httpClient, times(2)).send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class));
	}

	@Test
	void parsesValidGeminiResponseIncludingCodeFences() {
		GeminiLlmClient client = new GeminiLlmClient(new Settings(), objectMapper);
		String body = """
				{
				  "candidates": [{
				    "content": {
				      "parts": [{
				        "text": "```json\\n[{\\"field\\":\\"DELIVERABLE\\",\\"label\\":\\"CONFIRMED\\",\\"quote\\":\\"website\\"}]\\n```"
				      }]
				    }
				  }]
				}
				""";

		List<Item> items = client.parseGeminiResponse(body);

		assertThat(items).containsExactly(
				new Item(Field.DELIVERABLE, Label.CONFIRMED, "website")
		);
	}

	@Test
	void throwsOnInvalidJsonOrNonArrayPayload() {
		GeminiLlmClient client = new GeminiLlmClient(new Settings(), objectMapper);
		String badBody = """
				{
				  "candidates": [{
				    "content": {
				      "parts": [{ "text": "not-json" }]
				    }
				  }]
				}
				""";
		String objectBody = """
				{
				  "candidates": [{
				    "content": {
				      "parts": [{ "text": "{}" }]
				    }
				  }]
				}
				""";

		assertThatThrownBy(() -> client.parseGeminiResponse(badBody))
				.isInstanceOf(IllegalStateException.class);
		assertThatThrownBy(() -> client.parseGeminiResponse(objectBody))
				.isInstanceOf(IllegalStateException.class)
				.hasMessageContaining("array");
	}
}
