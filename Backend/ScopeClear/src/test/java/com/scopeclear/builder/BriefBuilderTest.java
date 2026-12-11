package com.scopeclear.builder;

import com.scopeclear.model.Field;
import com.scopeclear.model.Item;
import com.scopeclear.model.Label;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class BriefBuilderTest {

	private final BriefBuilder briefBuilder = new BriefBuilder();

	@Test
	void buildsBriefUsingOnlyConfirmedItems() {
		List<Item> items = List.of(
				new Item(Field.DELIVERABLE, Label.CONFIRMED, "website"),
				new Item(Field.PAGES, Label.CONFIRMED, " Home "),
				new Item(Field.PAGES, Label.CONFIRMED, "Contact"),
				new Item(Field.STYLE, Label.UNCLEAR, "modern"),
				new Item(Field.DEADLINE, Label.UNCLEAR, "quickly")
		);

		String brief = briefBuilder.build(items);

		assertThat(brief).contains("Deliverable: website");
		assertThat(brief).contains("Pages: Home, Contact");
		assertThat(brief).contains("Style: To be confirmed");
		assertThat(brief).contains("Deadline: To be confirmed");
		assertThat(brief).doesNotContain("modern");
		assertThat(brief).doesNotContain("quickly");
	}

	@Test
	void usesToBeConfirmedForAllFieldsWhenNoItemsConfirmedOrNullElements() {
		String brief = briefBuilder.build(Arrays.asList(
				null,
				new Item(Field.DEADLINE, Label.MISSING, "none"),
				new Item(Field.STYLE, Label.CONFIRMED, "  ")
		));

		for (Field field : Field.values()) {
			assertThat(brief).contains(field.displayName() + ": " + BriefBuilder.TO_BE_CONFIRMED);
		}
		assertThat(briefBuilder.build(null)).isEqualTo(brief);
	}
}
