package com.grioteproject.ai.intelligence.validation;

/**
 * The citations of an answer and how many of them their passage supports: the "share of verified
 * citations" of the dossier (section 12).
 */
public record CitationReport(int citations, int supported) {

    public static final CitationReport NONE = new CitationReport(0, 0);

    public CitationReport {
        if (citations < 0 || supported < 0 || supported > citations) {
            throw new IllegalArgumentException("0 <= supported <= citations");
        }
    }
}
