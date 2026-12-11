package com.scopeclear.rules;

import com.scopeclear.model.Field;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.regex.Pattern;

@Component
public class VagueWords {

	public record VagueTerm(Field defaultField, Pattern pattern) {
	}

	private static final List<VagueTerm> TERMS = List.of(
			term("modern", Field.STYLE),
			term("simple", Field.STYLE),
			term("nice", Field.STYLE),
			term("quickly", Field.DEADLINE),
			term("ASAP", Field.DEADLINE),
			term("a few", Field.PAGES),
			term("some", Field.FEATURES),
			term("maybe", Field.FEATURES),
			term("about", Field.DEADLINE),
			term("around", Field.DEADLINE)
	);

	public List<VagueTerm> terms() {
		return TERMS;
	}

	private static VagueTerm term(String phrase, Field defaultField) {
		String regex = "\\b" + Pattern.quote(phrase).replace(" ", "\\E[\\s\\u00A0]+\\Q") + "\\b";
		return new VagueTerm(defaultField, Pattern.compile(regex, Pattern.CASE_INSENSITIVE));
	}
}
