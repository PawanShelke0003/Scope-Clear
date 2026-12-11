package com.scopeclear.rules;

import com.scopeclear.model.Field;
import com.scopeclear.model.Item;
import com.scopeclear.model.Label;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class RuleEngineTest {

	private final VagueWords vagueWords = new VagueWords();
	private final WebsiteChecklist checklist = new WebsiteChecklist();
	private final RuleEngine ruleEngine = new RuleEngine();

	@Test
	void maybeFivePagesDowngradesConfirmedToUnclear() {
		List<Item> extracted = List.of(
				new Item(Field.PAGES, Label.CONFIRMED, "Maybe 5 pages")
		);

		List<Item> afterRules = ruleEngine.applyLabelRules(extracted, vagueWords.terms());
		List<Item> afterVague = ruleEngine.addVagueTerms(afterRules, "Maybe 5 pages", vagueWords.terms());
		List<Item> finalItems = ruleEngine.dedupe(afterVague);

		assertThat(finalItems).containsExactly(
				new Item(Field.PAGES, Label.UNCLEAR, "Maybe 5 pages")
		);
	}

	@Test
	void buildAModernWebsiteQuicklyProducesOneConfirmedTwoUnclearSixMissing() {
		String text = "Build a modern website quickly.";
		List<Item> aiItems = List.of(
				new Item(Field.DELIVERABLE, Label.CONFIRMED, "website"),
				new Item(Field.STYLE, Label.CONFIRMED, "modern"),
				new Item(Field.DEADLINE, Label.CONFIRMED, "quickly")
		);

		List<Item> items = ruleEngine.dedupe(
				ruleEngine.addVagueTerms(
						ruleEngine.applyLabelRules(aiItems, vagueWords.terms()),
						text,
						vagueWords.terms()
				)
		);
		List<Field> missing = ruleEngine.findMissing(items, checklist.fields());

		assertThat(items.stream().filter(i -> i.label() == Label.CONFIRMED)).hasSize(1);
		assertThat(items.stream().filter(i -> i.label() == Label.UNCLEAR)).hasSize(2);
		assertThat(missing).hasSize(6);
	}

	@Test
	void addsMissedVagueTermsWhenAiReturnsNothing() {
		String text = "Need an awesome website ASAP with a few features.";

		List<Item> items = ruleEngine.dedupe(
				ruleEngine.addVagueTerms(List.of(), text, vagueWords.terms())
		);

		assertThat(items).extracting(Item::quote).containsExactlyInAnyOrder("ASAP", "a few");
		assertThat(items).allMatch(item -> item.label() == Label.UNCLEAR);
	}

	@Test
	void dedupeNormalizesSmartQuotesAndAppliesWeakerLabelAcrossField() {
		List<Item> items = List.of(
				new Item(Field.PAGES, Label.CONFIRMED, "\u201C5 pages\u201D"),
				new Item(Field.PAGES, Label.UNCLEAR, "\"5  pages\""),
				new Item(Field.PAGES, Label.CONFIRMED, "Home page")
		);

		List<Item> deduped = ruleEngine.dedupe(items);

		assertThat(deduped).containsExactly(
				new Item(Field.PAGES, Label.UNCLEAR, "\u201C5 pages\u201D"),
				new Item(Field.PAGES, Label.UNCLEAR, "Home page")
		);
	}

	@Test
	void handlesNullEntriesAndKeepsCleanConfirmedItems() {
		List<Item> items = Arrays.asList(
				null,
				new Item(null, Label.CONFIRMED, "website"),
				new Item(Field.DELIVERABLE, null, "website"),
				new Item(Field.DELIVERABLE, Label.CONFIRMED, "website"),
				new Item(Field.DEADLINE, Label.MISSING, "")
		);

		List<Item> ruled = ruleEngine.applyLabelRules(items, vagueWords.terms());
		List<Item> deduped = ruleEngine.dedupe(ruled);
		List<Field> missing = ruleEngine.findMissing(deduped, checklist.fields());

		assertThat(deduped).containsExactly(
				new Item(Field.DELIVERABLE, Label.CONFIRMED, "website"),
				new Item(Field.DEADLINE, Label.MISSING, "")
		);
		assertThat(missing).contains(Field.DEADLINE).doesNotContain(Field.DELIVERABLE);
	}
}
