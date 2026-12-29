package com.grioteproject.ai.knowledge;

/** The corpus cannot be searched: nothing is indexed yet, or the index cannot be read. */
public class KnowledgeUnavailableException extends RuntimeException {

    public KnowledgeUnavailableException(String message) {
        super(message);
    }

    public KnowledgeUnavailableException(String message, Throwable cause) {
        super(message, cause);
    }
}
