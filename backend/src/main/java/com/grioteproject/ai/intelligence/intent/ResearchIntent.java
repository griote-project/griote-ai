package com.grioteproject.ai.intelligence.intent;

/** What a research question asks for. Each kind maps to a way of answering. */
public enum ResearchIntent {
    /** Find out what has been done: needs the corpus. */
    LITERATURE("un état de l'art ou la recherche de travaux existants"),
    PROBLEM_STATEMENT("la formulation d'une problématique ou d'une question de recherche"),
    METHODOLOGY("le choix ou la justification d'une méthode"),
    WRITING("la structure ou la rédaction d'un travail"),
    CONCEPT("l'explication d'une notion"),
    CONVERSATIONAL("un échange de politesse");

    private final String description;

    ResearchIntent(String description) {
        this.description = description;
    }

    /** French, for the prompt. */
    public String description() {
        return description;
    }
}
