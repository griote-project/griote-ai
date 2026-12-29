package com.grioteproject.ai.knowledge.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ChunkerTest {

    @Test
    @DisplayName("names each Markdown passage by the section it starts in")
    void markdownSections() {
        List<TextChunk> chunks = new Chunker(20, 40, 5).split("""
                # Introduction

                Les réseaux de capteurs sont partout dans les villes.

                ## Méthode

                Nous mesurons la consommation de chaque nœud pendant un mois.
                """);

        assertThat(chunks).extracting(TextChunk::locator).containsExactly("Introduction", "Méthode");
        assertThat(chunks.getLast().content()).startsWith("## Méthode").contains("consommation");
    }

    @Test
    @DisplayName("gives a PDF passage its outline entry and the pages it spans")
    void pdfPages() {
        ExtractedText text = new ExtractedText(List.of(
                new ExtractedText.Part(null, 1, "Résumé du mémoire sur l'énergie des réseaux de capteurs urbains."),
                new ExtractedText.Part("2.1 Méthode", 12, "Le protocole regroupe les messages."),
                new ExtractedText.Part(null, 13, "Il réduit la consommation de moitié.")));

        List<TextChunk> chunks = new Chunker(20, 40, 0).split(text);

        assertThat(chunks).extracting(TextChunk::locator).containsExactly("p. 1", "2.1 Méthode, p. 12-13");
    }

    @Test
    @DisplayName("cuts a paragraph longer than a passage between sentences")
    void longParagraph() {
        String sentence = "Cette phrase compte assez de mots pour peser. ";
        List<TextChunk> chunks = new Chunker(25, 30, 0).split(sentence.repeat(10));

        assertThat(chunks).hasSizeGreaterThan(1);
        assertThat(chunks).allSatisfy(chunk -> assertThat(chunk.content()).endsWith("."));
        assertThat(chunks).extracting(TextChunk::ordinal).startsWith(0, 1);
    }

    @Test
    @DisplayName("produces nothing from headings alone, and refuses an overlap as large as a passage")
    void edges() {
        assertThat(new Chunker(20, 40, 5).split("# Titre\n\n## Sous-titre")).isEmpty();
        assertThatThrownBy(() -> new Chunker(20, 40, 20)).isInstanceOf(IllegalArgumentException.class);
    }
}
