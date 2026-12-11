package com.scopeclear.rules;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;

class VagueWordsTest {

	private final VagueWords vagueWords = new VagueWords();

	@ParameterizedTest
	@ValueSource(strings = {
			"modern", "simple", "quickly", "ASAP", "a few",
			"some", "nice", "maybe", "about", "around"
	})
	void matchesEveryConfiguredVagueWord(String term) {
		boolean matched = vagueWords.terms().stream()
				.anyMatch(v -> v.pattern().matcher("Need " + term + " work").find());

		assertThat(matched).isTrue();
	}

	@ParameterizedTest
	@ValueSource(strings = {"awesome", "venice", "roundabout", "nicely", "simplify"})
	void respectsWordBoundaries(String nonMatchingWord) {
		boolean matched = vagueWords.terms().stream()
				.anyMatch(v -> v.pattern().matcher(nonMatchingWord).find());

		assertThat(matched).isFalse();
	}

	@Test
	void matchesMultiWordTermAcrossNonBreakingSpaces() {
		boolean matched = vagueWords.terms().stream()
				.anyMatch(v -> v.pattern().matcher("Need a\u00A0few pages").find());

		assertThat(matched).isTrue();
	}
}
