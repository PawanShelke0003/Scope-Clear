package com.scopeclear.model;

import java.util.List;
import java.util.Objects;

public record AnalyzeResponse(
		List<Item> items,
		List<Field> missing,
		String brief,
		List<String> questions,
		boolean aiOk
) {
	public AnalyzeResponse {
		items = items == null ? List.of() : items.stream().filter(Objects::nonNull).toList();
		missing = missing == null ? List.of() : missing.stream().filter(Objects::nonNull).toList();
		questions = questions == null ? List.of() : questions.stream().filter(Objects::nonNull).toList();
	}
}
