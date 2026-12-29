package com.grioteproject.ai.knowledge.domain;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Cuts a text into passages of about {@code targetTokens}, on paragraph boundaries, so that a
 * passage reads on its own when it is cited. A passage repeats the last paragraph of the one
 * before when it is short, so that an idea split across two passages is found in both. Its
 * locator is what the user sees next to the citation: the nearest heading, and the pages when
 * the file has pages ("Méthode, p. 12-13").
 */
public final class Chunker {

    private static final Pattern HEADING = Pattern.compile("^#{1,6}\\s+(.+)$");
    private static final Pattern SENTENCE_END = Pattern.compile("(?<=[.!?])\\s+");
    private static final String START = "Début";

    private final int targetTokens;
    private final int maxTokens;
    private final int overlapTokens;

    public Chunker(int targetTokens, int maxTokens, int overlapTokens) {
        if (targetTokens <= 0 || maxTokens < targetTokens || overlapTokens < 0 || overlapTokens >= targetTokens) {
            throw new IllegalArgumentException("need 0 <= overlap < target <= max");
        }
        this.targetTokens = targetTokens;
        this.maxTokens = maxTokens;
        this.overlapTokens = overlapTokens;
    }

    public List<TextChunk> split(String markdown) {
        return split(ExtractedText.markdown(markdown));
    }

    public List<TextChunk> split(ExtractedText text) {
        List<Block> blocks = new ArrayList<>();
        String section = START;
        for (ExtractedText.Part part : text.parts()) {
            if (part.heading() != null && !part.heading().isBlank()) {
                section = part.heading().strip();
            }
            section = blocks(part.text(), section, part.page(), blocks);
        }
        List<TextChunk> chunks = new ArrayList<>();
        List<Block> current = new ArrayList<>();
        int tokens = 0;
        for (Block block : blocks) {
            if (!current.isEmpty() && tokens + block.tokens() > targetTokens) {
                chunks.add(chunk(chunks.size(), current));
                Block last = current.getLast();
                current = new ArrayList<>();
                tokens = 0;
                if (last.tokens() <= overlapTokens && !last.heading()) {
                    current.add(last);
                    tokens = last.tokens();
                }
            }
            current.add(block);
            tokens += block.tokens();
        }
        if (current.stream().anyMatch(block -> !block.heading())) {
            chunks.add(chunk(chunks.size(), current));
        }
        return chunks;
    }

    /** Estimated like the rest of Griote AI: about four characters per token. */
    static int tokens(String text) {
        return (text.length() + 3) / 4;
    }

    private TextChunk chunk(int ordinal, List<Block> blocks) {
        String content = String.join("\n\n", blocks.stream().map(Block::text).toList());
        return new TextChunk(ordinal, locator(blocks), content, tokens(content));
    }

    /** The section where the passage starts (a heading opening the passage names it), then its pages. */
    static String locator(List<Block> blocks) {
        String section = blocks.getFirst().section();
        Integer first = blocks.getFirst().page();
        Integer last = blocks.getLast().page();
        if (first == null) {
            return section;
        }
        String pages = last == null || last.equals(first) ? "p. " + first : "p. " + first + "-" + last;
        return START.equals(section) ? pages : section + ", " + pages;
    }

    /** Appends the blocks of one part and returns the section in force at its end. */
    private String blocks(String part, String startSection, Integer page, List<Block> blocks) {
        String section = startSection;
        for (String paragraph : part.replace("\r\n", "\n").split("\n\\s*\n")) {
            String text = paragraph.strip();
            if (text.isEmpty()) {
                continue;
            }
            var heading = HEADING.matcher(text.lines().findFirst().orElse(""));
            if (heading.matches() && text.lines().count() == 1) {
                section = heading.group(1).strip();
                blocks.add(new Block(text, section, page, true));
                continue;
            }
            for (String piece : bounded(text)) {
                blocks.add(new Block(piece, section, page, false));
            }
        }
        return section;
    }

    /** A paragraph longer than a passage is cut between sentences. */
    private List<String> bounded(String paragraph) {
        if (tokens(paragraph) <= maxTokens) {
            return List.of(paragraph);
        }
        List<String> pieces = new ArrayList<>();
        StringBuilder piece = new StringBuilder();
        for (String sentence : SENTENCE_END.split(paragraph)) {
            if (!piece.isEmpty() && tokens(piece + " " + sentence) > targetTokens) {
                pieces.add(piece.toString());
                piece.setLength(0);
            }
            if (!piece.isEmpty()) {
                piece.append(' ');
            }
            piece.append(sentence);
        }
        if (!piece.isEmpty()) {
            pieces.add(piece.toString());
        }
        return pieces;
    }

    record Block(String text, String section, Integer page, boolean heading) {

        int tokens() {
            return Chunker.tokens(text);
        }
    }
}
