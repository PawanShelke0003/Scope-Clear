package com.scopeclear.builder;

import com.scopeclear.model.Field;
import com.scopeclear.model.Item;
import com.scopeclear.model.Label;
import org.springframework.stereotype.Component;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Component
public class QuestionBuilder {

	public static final int MAX_QUESTIONS = 8;

	private static final Map<Field, String> QUESTION_TEMPLATES = createTemplates();

	public List<String> build(List<Item> items, List<Field> missing) {
		Set<Field> fieldsNeedingClarification = EnumSet.noneOf(Field.class);
		Map<Field, String> unclearQuotes = new EnumMap<>(Field.class);

		if (missing != null) {
			for (Field field : missing) {
				if (field != null) {
					fieldsNeedingClarification.add(field);
				}
			}
		}
		if (items != null) {
			for (Item item : items) {
				if (item != null && item.field() != null
						&& (item.label() == Label.UNCLEAR || item.label() == Label.MISSING)) {
					fieldsNeedingClarification.add(item.field());
					if (item.label() == Label.UNCLEAR && item.quote() != null && !item.quote().isBlank()) {
						unclearQuotes.putIfAbsent(item.field(), item.quote().trim());
					}
				}
			}
		}
		// EnumSet iterates in Field declaration order, which defines question priority.
		return fieldsNeedingClarification.stream()
				.limit(MAX_QUESTIONS)
				.map(field -> formatQuestion(field, unclearQuotes.get(field)))
				.toList();
	}

	private String formatQuestion(Field field, String unclearQuote) {
		String baseQuestion = QUESTION_TEMPLATES.get(field);
		if (unclearQuote == null || unclearQuote.isBlank()) {
			return baseQuestion;
		}
		String lowerFirst = Character.toLowerCase(baseQuestion.charAt(0)) + baseQuestion.substring(1);
		return "You mentioned \"" + unclearQuote + "\" — " + lowerFirst;
	}

	private static Map<Field, String> createTemplates() {
		Map<Field, String> templates = new EnumMap<>(Field.class);
		templates.put(Field.DEADLINE, "What is your target launch date or hard deadline?");
		templates.put(Field.PAGES, "Which specific pages or sections need to be included?");
		templates.put(Field.FEATURES, "Which core features or integrations are required for launch?");
		templates.put(Field.CONTENT, "Who will provide the copy, images, and brand assets, and when will they be ready?");
		templates.put(Field.STYLE, "What visual style, brand guidelines, or reference websites should we follow?");
		templates.put(Field.REVISIONS, "How many rounds of design and content revisions should be included?");
		templates.put(Field.HOSTING, "Where will the website be hosted, and who manages the domain and deployment?");
		templates.put(Field.DEFINITION_OF_DONE, "What specific criteria must be met for you to consider the project complete?");
		templates.put(Field.DELIVERABLE, "What exact deliverable are we building (e.g., marketing site, web app, landing page)?");
		return Map.copyOf(templates);
	}
}
