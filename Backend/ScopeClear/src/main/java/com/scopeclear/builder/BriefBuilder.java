package com.scopeclear.builder;

import com.scopeclear.model.Field;
import com.scopeclear.model.Item;
import com.scopeclear.model.Label;
import org.springframework.stereotype.Component;

import java.util.EnumMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Component
public class BriefBuilder {

	public static final String TO_BE_CONFIRMED = "To be confirmed";
	private static final String FIELD_SEPARATOR = ": ";
	private static final String QUOTE_DELIMITER = ", ";
	private static final String LINE_SEPARATOR = "\n";
	private static final List<Field> BRIEF_ORDER = List.of(
			Field.DELIVERABLE,
			Field.DEADLINE,
			Field.PAGES,
			Field.FEATURES,
			Field.CONTENT,
			Field.STYLE,
			Field.REVISIONS,
			Field.HOSTING,
			Field.DEFINITION_OF_DONE
	);

	public String build(List<Item> items) {
		Map<Field, Set<String>> confirmedQuotes = collectConfirmedQuotes(items);
		StringBuilder brief = new StringBuilder();
		for (int i = 0; i < BRIEF_ORDER.size(); i++) {
			Field field = BRIEF_ORDER.get(i);
			Set<String> quotes = confirmedQuotes.get(field);
			String value = (quotes == null || quotes.isEmpty())
					? TO_BE_CONFIRMED
					: String.join(QUOTE_DELIMITER, quotes);
			brief.append(field.displayName()).append(FIELD_SEPARATOR).append(value);
			if (i < BRIEF_ORDER.size() - 1) {
				brief.append(LINE_SEPARATOR);
			}
		}
		return brief.toString();
	}

	private Map<Field, Set<String>> collectConfirmedQuotes(List<Item> items) {
		Map<Field, Set<String>> confirmed = new EnumMap<>(Field.class);
		if (items == null) {
			return confirmed;
		}
		for (Item item : items) {
			if (item != null && item.field() != null && item.label() == Label.CONFIRMED
					&& item.quote() != null && !item.quote().isBlank()) {
				confirmed.computeIfAbsent(item.field(), k -> new LinkedHashSet<>()).add(item.quote().trim());
			}
		}
		return confirmed;
	}
}
