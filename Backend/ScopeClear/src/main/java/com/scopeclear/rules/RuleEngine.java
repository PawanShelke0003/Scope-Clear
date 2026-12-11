package com.scopeclear.rules;

import com.scopeclear.model.Field;
import com.scopeclear.model.Item;
import com.scopeclear.model.Label;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;

@Component
public class RuleEngine {

	public List<Item> applyLabelRules(List<Item> items, List<VagueWords.VagueTerm> vagueTerms) {
		if (items == null || items.isEmpty()) {
			return List.of();
		}
		List<VagueWords.VagueTerm> terms = vagueTerms == null ? List.of() : vagueTerms;
		List<Item> updated = new ArrayList<>(items.size());
		for (Item item : items) {
			if (!isValidEntry(item)) {
				continue;
			}
			if (item.label() == Label.CONFIRMED && containsVagueWord(item.quote(), terms)) {
				updated.add(new Item(item.field(), Label.UNCLEAR, item.quote()));
			} else {
				updated.add(item);
			}
		}
		return List.copyOf(updated);
	}

	public List<Item> addVagueTerms(List<Item> items, String originalText, List<VagueWords.VagueTerm> vagueTerms) {
		List<Item> combined = new ArrayList<>();
		if (items != null) {
			for (Item item : items) {
				if (isValidEntry(item)) {
					combined.add(item);
				}
			}
		}
		if (originalText == null || originalText.isBlank() || vagueTerms == null || vagueTerms.isEmpty()) {
			return List.copyOf(combined);
		}
		for (VagueWords.VagueTerm term : vagueTerms) {
			if (term == null || term.pattern() == null || term.defaultField() == null) {
				continue;
			}
			Matcher matcher = term.pattern().matcher(originalText);
			if (matcher.find() && !isAlreadyCovered(combined, term)) {
				combined.add(new Item(term.defaultField(), Label.UNCLEAR, matcher.group()));
			}
		}
		return List.copyOf(combined);
	}

	public List<Item> dedupe(List<Item> items) {
		if (items == null || items.isEmpty()) {
			return List.of();
		}
		Map<Field, Label> weakestByField = resolveWeakestLabels(items);
		Map<ItemKey, Item> deduped = new LinkedHashMap<>();
		for (Item item : items) {
			if (!isValidEntry(item)) {
				continue;
			}
			String trimmedQuote = item.quote() == null ? "" : item.quote().trim();
			ItemKey key = new ItemKey(item.field(), normalizeQuote(trimmedQuote));
			Label fieldLabel = weakestByField.get(item.field());
			deduped.putIfAbsent(key, new Item(item.field(), fieldLabel, trimmedQuote));
		}
		return List.copyOf(deduped.values());
	}

	public List<Field> findMissing(List<Item> items, List<Field> checklistFields) {
		if (checklistFields == null || checklistFields.isEmpty()) {
			return List.of();
		}
		Set<Field> presentFields = EnumSet.noneOf(Field.class);
		if (items != null) {
			for (Item item : items) {
				if (isValidEntry(item) && item.label() != Label.MISSING) {
					presentFields.add(item.field());
				}
			}
		}
		return checklistFields.stream()
				.filter(field -> field != null && !presentFields.contains(field))
				.toList();
	}

	private boolean isValidEntry(Item item) {
		return item != null && item.field() != null && item.label() != null;
	}

	private boolean containsVagueWord(String text, List<VagueWords.VagueTerm> terms) {
		if (text == null || text.isBlank()) {
			return false;
		}
		for (VagueWords.VagueTerm term : terms) {
			if (term != null && term.pattern() != null && term.pattern().matcher(text).find()) {
				return true;
			}
		}
		return false;
	}

	private boolean isAlreadyCovered(List<Item> items, VagueWords.VagueTerm term) {
		for (Item item : items) {
			if (item.quote() != null && term.pattern().matcher(item.quote()).find()) {
				return true;
			}
		}
		return false;
	}

	private Map<Field, Label> resolveWeakestLabels(List<Item> items) {
		Map<Field, Label> weakestByField = new EnumMap<>(Field.class);
		for (Item item : items) {
			if (!isValidEntry(item)) {
				continue;
			}
			Label current = weakestByField.get(item.field());
			if (current == null || item.label().isWeakerThan(current)) {
				weakestByField.put(item.field(), item.label());
			}
		}
		return weakestByField;
	}

	private String normalizeQuote(String quote) {
		if (quote == null) {
			return "";
		}
		String replacedQuotes = quote
				.replace('\u2018', '\'')
				.replace('\u2019', '\'')
				.replace('\u201A', '\'')
				.replace('\u201B', '\'')
				.replace('\u2032', '\'')
				.replace('\u201C', '"')
				.replace('\u201D', '"')
				.replace('\u201E', '"')
				.replace('\u201F', '"')
				.replace('\u2033', '"');
		return replacedQuotes.replaceAll("[\\s\\u00A0]+", " ").trim().toLowerCase(Locale.ROOT);
	}

	private record ItemKey(Field field, String normalizedQuote) {
	}
}
