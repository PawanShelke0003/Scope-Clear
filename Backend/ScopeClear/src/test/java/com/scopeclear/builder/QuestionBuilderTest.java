package com.scopeclear.builder;

import com.scopeclear.model.Field;
import com.scopeclear.model.Item;
import com.scopeclear.model.Label;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class QuestionBuilderTest {

	private final QuestionBuilder questionBuilder = new QuestionBuilder();

	@Test
	void prioritizesQuestionsAndCapsAtEight() {
		List<Item> items = List.of(
				new Item(Field.DELIVERABLE, Label.UNCLEAR, "something"),
				new Item(Field.STYLE, Label.UNCLEAR, "modern"),
				new Item(Field.STYLE, Label.UNCLEAR, "nice")
		);
		List<Field> missing = List.of(
				Field.DEFINITION_OF_DONE,
				Field.HOSTING,
				Field.REVISIONS,
				Field.CONTENT,
				Field.FEATURES,
				Field.PAGES,
				Field.DEADLINE
		);

		List<String> questions = questionBuilder.build(items, missing);

		assertThat(questions).hasSize(8);
		assertThat(questions.get(0)).contains("deadline");
		assertThat(questions.get(1)).contains("pages");
		assertThat(questions.get(7)).contains("complete");
	}

	@Test
	void excludesConfirmedFieldsAndDeduplicatesAcrossItemsAndMissing() {
		List<Item> items = Arrays.asList(
				null,
				new Item(Field.DELIVERABLE, Label.CONFIRMED, "website"),
				new Item(Field.DEADLINE, Label.UNCLEAR, "quickly"),
				new Item(Field.PAGES, Label.MISSING, "")
		);

		List<String> questions = questionBuilder.build(items, List.of(Field.DEADLINE, Field.PAGES));

		assertThat(questions).hasSize(2);
		assertThat(questions.get(0)).isEqualTo("You mentioned \"quickly\" — what is your target launch date or hard deadline?");
		assertThat(questions.get(1)).isEqualTo("Which specific pages or sections need to be included?");
	}

	@Test
	void everyFieldHasNonBlankTemplateAndNullInputsReturnEmpty() {
		assertThat(questionBuilder.build(null, null)).isEmpty();
		for (Field field : Field.values()) {
			assertThat(questionBuilder.build(List.of(), List.of(field)))
					.hasSize(1)
					.allSatisfy(q -> assertThat(q).isNotBlank());
		}
	}
}
