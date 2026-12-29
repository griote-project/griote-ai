package com.grioteproject.ai.conversation.domain;

/** Titles of conversations: given by the user, or taken from the first question. */
public final class Title {

    public static final String UNTITLED = "Nouvelle conversation";
    public static final int MAX_LENGTH = 120;
    static final int DERIVED_LENGTH = 80;

    private Title() {
    }

    public static String requested(String title) {
        String clean = collapse(title);
        if (clean.isEmpty()) {
            return UNTITLED;
        }
        if (clean.length() > MAX_LENGTH) {
            throw new IllegalArgumentException("title is longer than " + MAX_LENGTH + " characters");
        }
        return clean;
    }

    public static String fromQuestion(String question) {
        String clean = collapse(question);
        if (clean.isEmpty()) {
            return UNTITLED;
        }
        return clean.length() <= DERIVED_LENGTH ? clean : clean.substring(0, DERIVED_LENGTH - 1).stripTrailing() + "…";
    }

    private static String collapse(String text) {
        return text == null ? "" : text.replaceAll("\\s+", " ").strip();
    }
}
