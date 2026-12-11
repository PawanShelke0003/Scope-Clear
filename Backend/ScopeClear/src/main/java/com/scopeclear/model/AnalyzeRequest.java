package com.scopeclear.model;

import com.scopeclear.config.Settings;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record AnalyzeRequest(
		@NotBlank(message = "Client request text is required.")
		@Size(max = Settings.MAX_INPUT_LENGTH, message = "Client request text must not exceed 3,000 characters.")
		String text
) {
}
