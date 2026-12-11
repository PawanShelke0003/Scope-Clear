package com.scopeclear.model;

public enum Field {
	DEADLINE("Deadline"),
	PAGES("Pages"),
	FEATURES("Features"),
	CONTENT("Content"),
	STYLE("Style"),
	REVISIONS("Revisions"),
	HOSTING("Hosting"),
	DEFINITION_OF_DONE("Definition of Done"),
	DELIVERABLE("Deliverable");

	private final String displayName;

	Field(String displayName) {
		this.displayName = displayName;
	}

	public String displayName() {
		return displayName;
	}
}
