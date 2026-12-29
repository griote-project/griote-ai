package com.grioteproject.ai.knowledge.adapter;

import com.grioteproject.ai.knowledge.domain.ExtractedText;
import com.grioteproject.ai.knowledge.port.TextExtractor;
import java.util.List;

/** The first extractor that knows the format reads it. */
public class CompositeTextExtractor implements TextExtractor {

    private final List<TextExtractor> extractors;

    public CompositeTextExtractor(List<TextExtractor> extractors) {
        this.extractors = List.copyOf(extractors);
    }

    @Override
    public boolean supports(String mediaType) {
        return extractors.stream().anyMatch(extractor -> extractor.supports(mediaType));
    }

    @Override
    public ExtractedText extract(String mediaType, byte[] content) {
        return extractors.stream()
                .filter(extractor -> extractor.supports(mediaType))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("no extractor for " + mediaType))
                .extract(mediaType, content);
    }
}
