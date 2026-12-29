package com.grioteproject.ai.knowledge.application;

import static org.assertj.core.api.Assertions.assertThat;

import com.grioteproject.ai.knowledge.SearchResult;
import com.grioteproject.ai.knowledge.domain.ReciprocalRankFusion;
import com.grioteproject.ai.knowledge.port.EmbeddingModel;
import com.grioteproject.ai.knowledge.port.EmbeddingUnavailableException;
import com.grioteproject.ai.knowledge.port.IndexReader;
import com.grioteproject.ai.knowledge.port.IndexReader.Ranked;
import com.grioteproject.ai.knowledge.port.IndexReader.StoredChunk;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class HybridSearchTest {

    private final UUID workA = UUID.randomUUID();
    private final UUID workB = UUID.randomUUID();
    private final FakeIndex index = new FakeIndex();

    @Test
    @DisplayName("keeps a confident vector hit, an ambiguous one only when the full text found it, never a weak one")
    void gradesInThreeClasses() {
        UUID confident = index.chunk(workA, "confident");
        UUID ambiguousConfirmed = index.chunk(workB, "confirmed");
        UUID ambiguousAlone = index.chunk(UUID.randomUUID(), "alone");
        UUID weak = index.chunk(UUID.randomUUID(), "weak");
        index.vector = List.of(ranked(confident, 0.8), ranked(ambiguousConfirmed, 0.5), ranked(ambiguousAlone, 0.5), ranked(weak, 0.3));
        index.lexical = List.of(ranked(ambiguousConfirmed, 0.2), ranked(weak, 0.1));

        SearchResult result = search(working()).search("question", 10);

        assertThat(result.lexicalOnly()).isFalse();
        assertThat(result.hits()).extracting(hit -> hit.title()).containsExactlyInAnyOrder("confident", "confirmed");
    }

    @Test
    @DisplayName("falls back to the full text alone when the embedding model is down, and says so")
    void lexicalWhenEmbeddingsDown() {
        UUID only = index.chunk(workA, "lexical");
        index.lexical = List.of(ranked(only, 0.1));

        SearchResult result = search(down()).search("question", 10);

        assertThat(result.lexicalOnly()).isTrue();
        assertThat(result.hits()).extracting(hit -> hit.title()).containsExactly("lexical");
    }

    @Test
    @DisplayName("takes at most two passages of one work, so that the sources are diverse")
    void diversifiesWorks() {
        UUID a1 = index.chunk(workA, "a1");
        UUID a2 = index.chunk(workA, "a2");
        UUID a3 = index.chunk(workA, "a3");
        UUID b1 = index.chunk(workB, "b1");
        index.vector = List.of(ranked(a1, 0.9), ranked(a2, 0.89), ranked(a3, 0.88), ranked(b1, 0.7));

        assertThat(search(working()).search("question", 10).hits()).extracting(hit -> hit.title()).containsExactly("a1", "a2", "b1");
    }

    private HybridSearch search(EmbeddingModel embeddings) {
        return new HybridSearch(index, embeddings, new ReciprocalRankFusion(ReciprocalRankFusion.PAPER_K), 40, 0.45, 0.6, 2);
    }

    private Ranked ranked(UUID chunk, double score) {
        return new Ranked(chunk, index.documents.get(chunk), score);
    }

    private static EmbeddingModel working() {
        return new Embeddings(false);
    }

    private static EmbeddingModel down() {
        return new Embeddings(true);
    }

    private record Embeddings(boolean down) implements EmbeddingModel {
        @Override
        public List<float[]> embed(List<String> texts, Purpose purpose) {
            if (down) {
                throw new EmbeddingUnavailableException("down");
            }
            return texts.stream().map(text -> new float[] {1f}).toList();
        }

        @Override
        public String name() {
            return "test";
        }

        @Override
        public boolean configured() {
            return true;
        }
    }

    private static final class FakeIndex implements IndexReader {
        final Map<UUID, UUID> documents = new HashMap<>();
        final Map<UUID, String> titles = new HashMap<>();
        List<Ranked> vector = List.of();
        List<Ranked> lexical = List.of();

        UUID chunk(UUID document, String title) {
            UUID id = UUID.randomUUID();
            documents.put(id, document);
            titles.put(id, title);
            return id;
        }

        @Override
        public boolean hasIndexedDocuments() {
            return true;
        }

        @Override
        public List<Ranked> nearest(float[] query, int limit) {
            return vector;
        }

        @Override
        public List<Ranked> lexical(String text, int limit) {
            return lexical;
        }

        @Override
        public List<StoredChunk> load(Collection<UUID> chunkIds) {
            return chunkIds.stream()
                    .map(id -> new StoredChunk(id, documents.get(id), "local:" + titles.get(id), titles.get(id), null, "texte", null))
                    .toList();
        }
    }
}
