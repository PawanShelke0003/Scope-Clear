package com.scopeclear.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "scopeclear")
public class Settings {

	public static final int MAX_INPUT_LENGTH = 3000;
	public static final int LLM_TIMEOUT_SECONDS = 15;
	public static final int RATE_LIMIT_MAX_REQUESTS = 10;
	public static final int RATE_LIMIT_WINDOW_SECONDS = 60;
	public static final String GEMINI_API_BASE_URL = "https://generativelanguage.googleapis.com/v1beta/models/";

	private Gemini gemini = new Gemini();
	private int maxInputLength = MAX_INPUT_LENGTH;
	private int llmTimeoutSeconds = LLM_TIMEOUT_SECONDS;
	private int rateLimitMaxRequests = RATE_LIMIT_MAX_REQUESTS;
	private int rateLimitWindowSeconds = RATE_LIMIT_WINDOW_SECONDS;

	public Gemini getGemini() {
		return gemini;
	}

	public void setGemini(Gemini gemini) {
		this.gemini = gemini == null ? new Gemini() : gemini;
	}

	public int getMaxInputLength() {
		return maxInputLength;
	}

	public void setMaxInputLength(int maxInputLength) {
		this.maxInputLength = maxInputLength;
	}

	public int getLlmTimeoutSeconds() {
		return llmTimeoutSeconds;
	}

	public void setLlmTimeoutSeconds(int llmTimeoutSeconds) {
		this.llmTimeoutSeconds = llmTimeoutSeconds;
	}

	public int getRateLimitMaxRequests() {
		return rateLimitMaxRequests;
	}

	public void setRateLimitMaxRequests(int rateLimitMaxRequests) {
		this.rateLimitMaxRequests = rateLimitMaxRequests;
	}

	public int getRateLimitWindowSeconds() {
		return rateLimitWindowSeconds;
	}

	public void setRateLimitWindowSeconds(int rateLimitWindowSeconds) {
		this.rateLimitWindowSeconds = rateLimitWindowSeconds;
	}

	public static class Gemini {

		private String apiKey = "";
		private String model = "";
		private String baseUrl = GEMINI_API_BASE_URL;

		public String getApiKey() {
			return apiKey;
		}

		public void setApiKey(String apiKey) {
			this.apiKey = apiKey == null ? "" : apiKey.trim();
		}

		public String getModel() {
			return model;
		}

		public void setModel(String model) {
			this.model = model == null ? "" : model.trim();
		}

		public String getBaseUrl() {
			return baseUrl;
		}

		public void setBaseUrl(String baseUrl) {
			this.baseUrl = (baseUrl == null || baseUrl.isBlank()) ? GEMINI_API_BASE_URL : baseUrl.trim();
		}
	}
}
