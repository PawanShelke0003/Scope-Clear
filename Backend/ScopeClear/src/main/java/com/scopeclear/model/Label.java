package com.scopeclear.model;

public enum Label {
	CONFIRMED(0),
	UNCLEAR(1),
	MISSING(2);

	private final int weaknessRank;

	Label(int weaknessRank) {
		this.weaknessRank = weaknessRank;
	}

	public boolean isWeakerThan(Label other) {
		return other == null || this.weaknessRank > other.weaknessRank;
	}
}
