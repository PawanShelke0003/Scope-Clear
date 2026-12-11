package com.scopeclear.llm;

import com.scopeclear.model.Item;

import java.util.List;

public interface LlmClient {

	List<Item> extract(String prompt);
}
