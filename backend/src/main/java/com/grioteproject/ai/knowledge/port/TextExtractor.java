package com.grioteproject.ai.knowledge.port;

import com.grioteproject.ai.knowledge.domain.ExtractedText;

/** Reads the text of a file. A file with no text layer (a scanned PDF) is an error, not an empty work. */
public interface TextExtractor {

    boolean supports(String mediaType);

    ExtractedText extract(String mediaType, byte[] content);
}
