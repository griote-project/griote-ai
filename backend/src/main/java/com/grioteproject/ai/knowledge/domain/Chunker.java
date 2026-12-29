package com.grioteproject.ai.knowledge.domain;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Cuts a Markdown text into passages of about {@code targetTokens}, on paragraph boundaries, so
 * that a passage reads on its own when it is cited. A passage repeats the last paragraph of the
 * one before when it is short, so that an idea split across two passages is found in both. Its
 * locator is the nearest heading: what the user sees next to the citation.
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
        List<Block> blocks = blocks(markdown);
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
        // The section where the passage starts: a heading opening the passage names it.
        return new TextChunk(ordinal, blocks.getFirst().section(), content, tokens(content));
    }

    private List<Block> blocks(String markdown) {
        List<Block> blocks = new ArrayList<>();
        String section = START;
        for (String paragraph : markdown.replace("\r\n", "\n").split("\n\\s*\n")) {
            String text = paragraph.strip();
            if (text.isEmpty()) {
                continue;
            }
            var heading = HEADING.matcher(text.lines().findFirst().orElse(""));
            if (heading.matches() && text.lines().count() == 1) {
                section = heading.group(1).strip();
                blocks.add(new Block(text, section, true));
                continue;
            }
            for (String piece : bounded(text)) {
                blocks.add(new Block(piece, section, false));
            }
        }
        return blocks;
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

    private record Block(String text, String section, boolean heading) {

        int tokens() {
            return Chunker.tokens(text);
        }
    }
}
