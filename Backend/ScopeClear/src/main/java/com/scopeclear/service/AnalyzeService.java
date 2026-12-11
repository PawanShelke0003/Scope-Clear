package com.scopeclear.service;

import com.scopeclear.builder.BriefBuilder;
import com.scopeclear.builder.QuestionBuilder;
import com.scopeclear.config.Settings;
import com.scopeclear.llm.LlmClient;
import com.scopeclear.llm.PromptTemplate;
import com.scopeclear.model.AnalyzeResponse;
import com.scopeclear.model.Field;
import com.scopeclear.model.Item;
import com.scopeclear.rules.QuoteVerifier;
import com.scopeclear.rules.RuleEngine;
import com.scopeclear.rules.VagueWords;
import com.scopeclear.rules.WebsiteChecklist;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

@Service
public class AnalyzeService {

	private static final Logger log = LoggerFactory.getLogger(AnalyzeService.class);
	private static final int LLM_EXECUTOR_THREADS = 4;

	private final LlmClient llmClient;
	private final PromptTemplate promptTemplate;
	private final QuoteVerifier quoteVerifier;
	private final VagueWords vagueWords;
	private final WebsiteChecklist websiteChecklist;
	private final RuleEngine ruleEngine;
	private final BriefBuilder briefBuilder;
	private final QuestionBuilder questionBuilder;
	private final Settings settings;
	private final ExecutorService llmExecutor;

	public AnalyzeService(
			LlmClient llmClient,
			PromptTemplate promptTemplate,
			QuoteVerifier quoteVerifier,
			VagueWords vagueWords,
			WebsiteChecklist websiteChecklist,
			RuleEngine ruleEngine,
			BriefBuilder briefBuilder,
			QuestionBuilder questionBuilder,
			Settings settings
	) {
		this.llmClient = llmClient;
		this.promptTemplate = promptTemplate;
		this.quoteVerifier = quoteVerifier;
		this.vagueWords = vagueWords;
		this.websiteChecklist = websiteChecklist;
		this.ruleEngine = ruleEngine;
		this.briefBuilder = briefBuilder;
		this.questionBuilder = questionBuilder;
		this.settings = settings;
		this.llmExecutor = Executors.newFixedThreadPool(LLM_EXECUTOR_THREADS, runnable -> {
			Thread thread = new Thread(runnable, "scopeclear-llm");
			thread.setDaemon(true);
			return thread;
		});
	}

	@PreDestroy
	public void shutdownExecutor() {
		llmExecutor.shutdownNow();
	}

	public AnalyzeResponse analyze(String originalText) {
		validateInput(originalText);
		String normalizedText = normalizeWhitespace(originalText);

		ExtractionResult extraction = extractWithTimeout(normalizedText);
		List<Item> verified = quoteVerifier.keepValid(extraction.items(), originalText);
		List<Item> ruled = ruleEngine.applyLabelRules(verified, vagueWords.terms());
		List<Item> withVagueTerms = ruleEngine.addVagueTerms(ruled, originalText, vagueWords.terms());
		List<Item> finalItems = ruleEngine.dedupe(withVagueTerms);
		List<Field> missing = ruleEngine.findMissing(finalItems, websiteChecklist.fields());
		String brief = briefBuilder.build(finalItems);
		List<String> questions = questionBuilder.build(finalItems, missing);

		return new AnalyzeResponse(finalItems, missing, brief, questions, extraction.aiOk());
	}

	private void validateInput(String text) {
		if (text == null || text.isBlank()) {
			throw new IllegalArgumentException("Client request text is required.");
		}
		int maxLength = settings.getMaxInputLength();
		if (text.length() > maxLength) {
			throw new IllegalArgumentException("Client request text must not exceed " + maxLength + " characters.");
		}
	}

	private String normalizeWhitespace(String text) {
		return text.replaceAll("[\\s\\u00A0]+", " ").trim();
	}

	private ExtractionResult extractWithTimeout(String normalizedText) {
		String prompt = promptTemplate.build(normalizedText);
		int timeoutSeconds = Math.max(1, settings.getLlmTimeoutSeconds());
		Future<List<Item>> future = llmExecutor.submit(() -> llmClient.extract(prompt));
		try {
			List<Item> items = future.get(timeoutSeconds, TimeUnit.SECONDS);
			return new ExtractionResult(items == null ? List.of() : items, true);
		} catch (InterruptedException ex) {
			Thread.currentThread().interrupt();
			future.cancel(true);
			log.warn("LLM extraction interrupted; falling back to rule-only analysis.");
			return new ExtractionResult(List.of(), false);
		} catch (Exception ex) {
			future.cancel(true);
			log.warn("LLM extraction failed ({}); falling back to rule-only analysis.", ex.getMessage());
			return new ExtractionResult(List.of(), false);
		}
	}

	private record ExtractionResult(List<Item> items, boolean aiOk) {
	}
}
