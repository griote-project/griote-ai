package com.grioteproject.ai.orchestration.domain;

/** What the user reads when the pipeline speaks for itself. French, like every user-facing text. */
public final class Messages {

    public static final String SOURCES_UNAVAILABLE = "Les travaux publiés sur Griote ne sont pas encore consultables "
            + "par Griote AI : cette réponse ne s'appuie pas sur eux.";
    public static final String NO_MATCHING_SOURCES = "Aucun travail publié sur Griote ne correspond à cette question : "
            + "la réponse ne cite pas de source.";
    public static final String HISTORY_TRUNCATED = "La conversation est longue : seuls ses derniers échanges ont été pris en compte.";
    public static final String ANSWER_TRUNCATED = "La réponse a atteint sa longueur maximale et peut être incomplète.";
    public static final String RETRACTED = "La réponse ne respectait pas les règles de citation ou de sécurité : elle est réécrite.";
    public static final String REFUSED_OUTPUT = "Je n'ai pas pu produire une réponse qui respecte mes règles de citation "
            + "et de sécurité. Reformulez votre question, ou précisez le travail auquel vous pensez.";

    private Messages() {
    }

    /** Asks the model to rewrite, quoting what was wrong (the feedback step of Self-Refine). */
    public static String rewriteRequest(String feedback) {
        return "Ta réponse précédente a été rejetée : " + feedback + " Réécris-la entièrement en respectant toutes les règles.";
    }
}
