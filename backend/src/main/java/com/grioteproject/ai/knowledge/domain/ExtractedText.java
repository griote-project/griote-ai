package com.grioteproject.ai.knowledge.domain;

import java.util.List;
import java.util.Objects;

/**
 * The text of a file, in reading order, cut into the parts its format knows: pages for a PDF,
 * one part for Markdown. A part may carry the heading of the section it belongs to (a PDF
 * outline entry); Markdown headings stay in the text, where the chunker reads them.
 */
public record ExtractedText(List<Part> parts) {

    public ExtractedText {
        parts = List.copyOf(parts);
    }

    public static ExtractedText markdown(String text) {
        return new ExtractedText(List.of(new Part(null, null, text)));
    }

    public boolean isBlank() {
        return parts.stream().allMatch(part -> part.text().isBlank());
    }

    /** {@code page} counts from 1, null when the format has no pages; {@code heading} may be null. */
    public record Part(String heading, Integer page, String text) {

        public Part {
            Objects.requireNonNull(text, "text");
            if (page != null && page < 1) {
                throw new IllegalArgumentException("pages count from 1");
            }
        }
    }
}
