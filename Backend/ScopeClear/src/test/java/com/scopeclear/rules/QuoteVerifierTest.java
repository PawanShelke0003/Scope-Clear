package com.scopeclear.rules;

import com.scopeclear.model.Field;
import com.scopeclear.model.Item;
import com.scopeclear.model.Label;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class QuoteVerifierTest {

	private final QuoteVerifier verifier = new QuoteVerifier();

	@Test
	void dropsInventedQuotesAndParaphrases() {
		String original = "Build a modern website quickly.";
		List<Item> aiItems = List.of(
				new Item(Field.DELIVERABLE, Label.CONFIRMED, "website"),
				new Item(Field.DEADLINE, Label.CONFIRMED, "by next Friday"),
				new Item(Field.STYLE, Label.UNCLEAR, "contemporary look")
		);

		List<Item> result = verifier.keepValid(aiItems, original);

		assertThat(result).containsExactly(
				new Item(Field.DELIVERABLE, Label.CONFIRMED, "website")
		);
	}

	@Test
	void matchesIgnoringCaseExtraSpacesNonBreakingSpacesAndSmartQuotes() {
		String original = "We need a \u201Cmodern\u201D\u00A0  website\nwith   \u20185 pages\u2019.";
		List<Item> aiItems = List.of(
				new Item(Field.STYLE, Label.UNCLEAR, "\"MODERN\" website"),
				new Item(Field.PAGES, Label.CONFIRMED, "with '5  pages'")
		);

		List<Item> result = verifier.keepValid(aiItems, original);

		assertThat(result).hasSize(2);
	}

	@Test
	void dropsNullBlankAndMissingItemsAndHandlesEmptyInputs() {
		String original = "Build a website.";
		List<Item> aiItems = Arrays.asList(
				null,
				new Item(null, Label.CONFIRMED, "website"),
				new Item(Field.DELIVERABLE, null, "website"),
				new Item(Field.DELIVERABLE, Label.CONFIRMED, "   "),
				new Item(Field.DEADLINE, Label.MISSING, "website"),
				new Item(Field.DELIVERABLE, Label.CONFIRMED, "website")
		);

		assertThat(verifier.keepValid(aiItems, original)).containsExactly(
				new Item(Field.DELIVERABLE, Label.CONFIRMED, "website")
		);
		assertThat(verifier.keepValid(null, original)).isEmpty();
		assertThat(verifier.keepValid(aiItems, null)).isEmpty();
		assertThat(verifier.keepValid(aiItems, "   ")).isEmpty();
	}
}
