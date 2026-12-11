package com.scopeclear.service;

import com.scopeclear.builder.BriefBuilder;
import com.scopeclear.builder.QuestionBuilder;
import com.scopeclear.config.Settings;
import com.scopeclear.llm.FakeLlmClient;
import com.scopeclear.llm.LlmClient;
import com.scopeclear.llm.PromptTemplate;
import com.scopeclear.model.AnalyzeResponse;
import com.scopeclear.model.Field;
import com.scopeclear.model.Item;
import com.scopeclear.model.Label;
import com.scopeclear.rules.QuoteVerifier;
import com.scopeclear.rules.RuleEngine;
import com.scopeclear.rules.VagueWords;
import com.scopeclear.rules.WebsiteChecklist;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AnalyzeServiceTest {

	private AnalyzeService createService(LlmClient llmClient, Settings settings) {
		return new AnalyzeService(
				llmClient,
				new PromptTemplate(),
				new QuoteVerifier(),
				new VagueWords(),
				new WebsiteChecklist(),
				new RuleEngine(),
				new BriefBuilder(),
				new QuestionBuilder(),
				settings
		);
	}

	@Test
	void buildAModernWebsiteQuicklyReturnsOneConfirmedTwoUnclearSixMissing() {
		LlmClient fakeAi = new FakeLlmClient(prompt -> List.of(
				new Item(Field.DELIVERABLE, Label.CONFIRMED, "website"),
				new Item(Field.STYLE, Label.CONFIRMED, "modern"),
				new Item(Field.DEADLINE, Label.CONFIRMED, "quickly")
		));
		AnalyzeService service = createService(fakeAi, new Settings());

		AnalyzeResponse response = service.analyze("Build a modern website quickly.");

		assertThat(response.aiOk()).isTrue();
		assertThat(response.items().stream().filter(i -> i.label() == Label.CONFIRMED)).hasSize(1);
		assertThat(response.items().stream().filter(i -> i.label() == Label.UNCLEAR)).hasSize(2);
		assertThat(response.missing()).hasSize(6);
		assertThat(response.brief()).contains("Deliverable: website");
		assertThat(response.brief()).contains("Style: To be confirmed");
		assertThat(response.brief()).contains("Deadline: To be confirmed");
		assertThat(response.questions()).hasSize(8);
	}

	@Test
	void dropsInventedQuoteReturnedByFakeAi() {
		LlmClient fakeAi = new FakeLlmClient(prompt -> List.of(
				new Item(Field.DELIVERABLE, Label.CONFIRMED, "website"),
				new Item(Field.DEADLINE, Label.CONFIRMED, "by October 15")
		));
		AnalyzeService service = createService(fakeAi, new Settings());

		AnalyzeResponse response = service.analyze("Build a website.");

		assertThat(response.items()).containsExactly(
				new Item(Field.DELIVERABLE, Label.CONFIRMED, "website")
		);
		assertThat(response.missing()).contains(Field.DEADLINE);
	}

	@Test
	void whenFakeAiThrowsReturnsAiOkFalseWithVagueTermsMissingFieldsAndQuestions() {
		LlmClient throwingAi = new FakeLlmClient(prompt -> {
			throw new IllegalStateException("Simulated LLM outage");
		});
		AnalyzeService service = createService(throwingAi, new Settings());

		AnalyzeResponse response = service.analyze("Build a modern website quickly.");

		assertThat(response.aiOk()).isFalse();
		assertThat(response.items()).extracting(Item::quote).containsExactlyInAnyOrder("modern", "quickly");
		assertThat(response.missing()).hasSize(7);
		assertThat(response.questions()).hasSize(8);
		assertThat(response.brief()).contains("Deliverable: To be confirmed");
	}

	@Test
	void maybeFivePagesMarksPagesAsUnclearNotConfirmed() {
		LlmClient fakeAi = new FakeLlmClient(prompt -> List.of(
				new Item(Field.PAGES, Label.CONFIRMED, "Maybe 5 pages")
		));
		AnalyzeService service = createService(fakeAi, new Settings());

		AnalyzeResponse response = service.analyze("Maybe 5 pages");

		assertThat(response.items()).containsExactly(
				new Item(Field.PAGES, Label.UNCLEAR, "Maybe 5 pages")
		);
		assertThat(response.brief()).contains("Pages: To be confirmed");
	}

	@Test
	void timesOutSlowLlmAndFallsBackGracefully() {
		Settings settings = new Settings();
		settings.setLlmTimeoutSeconds(1);
		LlmClient slowAi = new FakeLlmClient(prompt -> {
			try {
				Thread.sleep(2000);
			} catch (InterruptedException ex) {
				Thread.currentThread().interrupt();
			}
			return List.of(new Item(Field.DELIVERABLE, Label.CONFIRMED, "website"));
		});
		AnalyzeService service = createService(slowAi, settings);

		AnalyzeResponse response = service.analyze("Build a modern website.");

		assertThat(response.aiOk()).isFalse();
		assertThat(response.items()).extracting(Item::quote).containsExactly("modern");
	}

	@Test
	void rejectsEmptyAndOverLengthInput() {
		AnalyzeService service = createService(new FakeLlmClient(p -> List.of()), new Settings());

		assertThatThrownBy(() -> service.analyze("")).isInstanceOf(IllegalArgumentException.class);
		assertThatThrownBy(() -> service.analyze("   ")).isInstanceOf(IllegalArgumentException.class);
		assertThatThrownBy(() -> service.analyze("a".repeat(Settings.MAX_INPUT_LENGTH + 1)))
				.isInstanceOf(IllegalArgumentException.class);
	}
}
