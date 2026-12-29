package com.grioteproject.ai.knowledge.adapter;

import com.grioteproject.ai.knowledge.domain.ExtractedText;
import com.grioteproject.ai.knowledge.port.TextExtractor;
import java.nio.charset.StandardCharsets;
import java.util.Set;

public class MarkdownTextExtractor implements TextExtractor {

    private static final Set<String> TYPES = Set.of("text/markdown", "text/plain");

    @Override
    public boolean supports(String mediaType) {
        return TYPES.contains(mediaType);
    }

    @Override
    public ExtractedText extract(String mediaType, byte[] content) {
        return ExtractedText.markdown(new String(content, StandardCharsets.UTF_8));
    }
}
