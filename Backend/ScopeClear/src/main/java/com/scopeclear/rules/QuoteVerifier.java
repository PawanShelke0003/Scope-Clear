package com.scopeclear.rules;

import com.scopeclear.model.Item;
import com.scopeclear.model.Label;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

@Component
public class QuoteVerifier {

	public List<Item> keepValid(List<Item> items, String originalText) {
		if (items == null || items.isEmpty() || originalText == null || originalText.isBlank()) {
			return List.of();
		}
		String normalizedOriginal = normalize(originalText);
		List<Item> valid = new ArrayList<>();
		for (Item item : items) {
			if (isValidItem(item, normalizedOriginal)) {
				valid.add(item);
			}
		}
		return List.copyOf(valid);
	}

	private boolean isValidItem(Item item, String normalizedOriginal) {
		if (item == null || item.field() == null || item.label() == null || item.label() == Label.MISSING) {
			return false;
		}
		String normalizedQuote = normalize(item.quote());
		return !normalizedQuote.isEmpty() && normalizedOriginal.contains(normalizedQuote);
	}

	private String normalize(String value) {
		if (value == null) {
			return "";
		}
		String replacedQuotes = value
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
		return replacedQuotes
				.replaceAll("[\\s\\u00A0]+", " ")
				.trim()
				.toLowerCase(Locale.ROOT);
	}
}
