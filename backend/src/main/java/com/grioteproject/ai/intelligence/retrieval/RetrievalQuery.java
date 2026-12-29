package com.grioteproject.ai.intelligence.retrieval;

/** {@code subject} is the user, so that only works they may read come back (dossier, section 7). */
public record RetrievalQuery(String text, String subject, int limit) {
}
