package com.scopeclear.llm;

import com.scopeclear.model.Item;

import java.util.List;
import java.util.function.Function;

public class FakeLlmClient implements LlmClient {

	private final Function<String, List<Item>> behavior;

	public FakeLlmClient(Function<String, List<Item>> behavior) {
		this.behavior = behavior;
	}

	@Override
	public List<Item> extract(String prompt) {
		return behavior.apply(prompt);
	}
}
