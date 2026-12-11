package com.scopeclear.rules;

import com.scopeclear.model.Field;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class WebsiteChecklist {

	private static final List<Field> CHECKLIST_FIELDS = List.of(Field.values());

	public List<Field> fields() {
		return CHECKLIST_FIELDS;
	}
}
