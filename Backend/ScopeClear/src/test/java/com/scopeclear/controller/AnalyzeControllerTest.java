package com.scopeclear.controller;

import com.scopeclear.config.Settings;
import com.scopeclear.model.AnalyzeResponse;
import com.scopeclear.model.Field;
import com.scopeclear.model.Item;
import com.scopeclear.model.Label;
import com.scopeclear.service.AnalyzeService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(AnalyzeController.class)
@Import(Settings.class)
class AnalyzeControllerTest {

	@Autowired
	private MockMvc mockMvc;

	@MockitoBean
	private AnalyzeService analyzeService;

	@Test
	void returnsOkForValidRequest() throws Exception {
		AnalyzeResponse response = new AnalyzeResponse(
				List.of(new Item(Field.DELIVERABLE, Label.CONFIRMED, "website")),
				List.of(Field.DEADLINE),
				"Deliverable: website",
				List.of("What is your target launch date or hard deadline?"),
				true
		);
		when(analyzeService.analyze("Build a website.")).thenReturn(response);

		mockMvc.perform(post("/api/analyze")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"text\":\"Build a website.\"}"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.aiOk").value(true))
				.andExpect(jsonPath("$.items[0].field").value("DELIVERABLE"))
				.andExpect(jsonPath("$.items[0].label").value("CONFIRMED"))
				.andExpect(jsonPath("$.missing[0]").value("DEADLINE"));
	}

	@Test
	void rejectsEmptyAndNullInputWithBadRequest() throws Exception {
		mockMvc.perform(post("/api/analyze")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"text\":\"   \"}"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.error").value("VALIDATION_ERROR"));

		mockMvc.perform(post("/api/analyze")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{}"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.error").value("VALIDATION_ERROR"));
	}

	@Test
	void rejectsOverLengthInputWithBadRequest() throws Exception {
		String overLimit = "x".repeat(Settings.MAX_INPUT_LENGTH + 1);

		mockMvc.perform(post("/api/analyze")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"text\":\"" + overLimit + "\"}"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.error").value("VALIDATION_ERROR"));
	}

	@Test
	void rejectsMalformedJsonWithBadRequest() throws Exception {
		mockMvc.perform(post("/api/analyze")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{bad-json"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.error").value("INVALID_REQUEST"));
	}

	@Test
	void handlesIllegalArgumentAndUnexpectedErrors() throws Exception {
		when(analyzeService.analyze("bad-arg")).thenThrow(new IllegalArgumentException("Bad argument"));
		mockMvc.perform(post("/api/analyze")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"text\":\"bad-arg\"}"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.error").value("VALIDATION_ERROR"))
				.andExpect(jsonPath("$.message").value("Bad argument"));

		when(analyzeService.analyze("boom")).thenThrow(new RuntimeException("unexpected"));
		mockMvc.perform(post("/api/analyze")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"text\":\"boom\"}"))
				.andExpect(status().isInternalServerError())
				.andExpect(jsonPath("$.error").value("INTERNAL_ERROR"));
	}
}
