package com.scopeclear.controller;

import com.scopeclear.model.AnalyzeRequest;
import com.scopeclear.model.AnalyzeResponse;
import com.scopeclear.service.AnalyzeService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class AnalyzeController {

	private final AnalyzeService analyzeService;

	public AnalyzeController(AnalyzeService analyzeService) {
		this.analyzeService = analyzeService;
	}

	@PostMapping("/analyze")
	public AnalyzeResponse analyze(@Valid @RequestBody AnalyzeRequest request) {
		return analyzeService.analyze(request.text());
	}
}
