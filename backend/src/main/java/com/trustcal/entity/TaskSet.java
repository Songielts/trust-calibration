package com.trustcal.entity;

/**
 * Which set of 16 questions the study uses. STANDARD is the original set (the one in the A2 report);
 * HARD was written so that real language models make mistakes, mostly with modified versions of
 * well-known puzzles, so that a measured capability signal differs between topics.
 */
public enum TaskSet {
    STANDARD("Standard questions (original study)"),
    HARD("Harder questions (trip up language models)");

    private final String label;

    TaskSet(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
