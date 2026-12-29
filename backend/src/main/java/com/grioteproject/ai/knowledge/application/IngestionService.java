package com.grioteproject.ai.knowledge.application;

import com.grioteproject.ai.integration.CanonicalWork;
import com.grioteproject.ai.integration.ChangesPage;
import com.grioteproject.ai.integration.ScientificSourceConnector;
import com.grioteproject.ai.integration.WorkChange;
import com.grioteproject.ai.integration.WorkFile;
import com.grioteproject.ai.knowledge.CorpusSynchronizer;
import com.grioteproject.ai.knowledge.SyncReport;
import com.grioteproject.ai.knowledge.domain.Chunker;
import com.grioteproject.ai.knowledge.domain.TextChunk;
import com.grioteproject.ai.knowledge.port.EmbeddingModel;
import com.grioteproject.ai.knowledge.port.IndexWriter;
import com.grioteproject.ai.knowledge.port.IngestionJournal;
import com.grioteproject.ai.knowledge.port.IngestionJournal.State;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * The ingestion of the dossier (section 9): fetch, chunk, embed, index, one work at a time, each
 * step written to the journal. A work whose content did not change is left alone; a work whose
 * chunks are stored but not all embedded resumes at the embedding. A work that fails does not
 * stop the others.
 */
public class IngestionService implements CorpusSynchronizer {

    /** Formats the ingestion reads today. PDF needs an extractor, the next step of Evolution 1. */
    static final Set<String> TEXT_TYPES = Set.of("text/markdown", "text/plain");
    static final int MAX_BYTES = 5 * 1024 * 1024;

    private final ScientificSourceConnector source;
    private final IndexWriter index;
    private final IngestionJournal journal;
    private final EmbeddingModel embeddings;
    private final Chunker chunker;
    private final int batchSize;
    private final Clock clock;

    public IngestionService(ScientificSourceConnector source, IndexWriter index, IngestionJournal journal,
                            EmbeddingModel embeddings, Chunker chunker, int batchSize, Clock clock) {
        this.source = source;
        this.index = index;
        this.journal = journal;
        this.embeddings = embeddings;
        this.chunker = chunker;
        this.batchSize = batchSize;
        this.clock = clock;
    }

    @Override
    public SyncReport synchronize() {
        if (!embeddings.configured()) {
            return SyncReport.skippedRun();
        }
        Map<State, Integer> counts = new LinkedHashMap<>();
        Set<String> listed = new HashSet<>();
        String cursor = null;
        do {
            ChangesPage page = source.listChanges(null, cursor);
            for (WorkChange change : page.changes()) {
                listed.add(change.sourceRef());
                State outcome = change.kind() == WorkChange.Kind.DELETED ? withdraw(change.sourceRef()) : ingest(change.sourceRef());
                counts.merge(outcome, 1, Integer::sum);
            }
            cursor = page.nextCursor();
        } while (cursor != null);
        // A full listing is authoritative: what the source no longer lists was withdrawn.
        for (String indexed : index.sourceRefs()) {
            if (!listed.contains(indexed)) {
                counts.merge(withdraw(indexed), 1, Integer::sum);
            }
        }
        return new SyncReport(counts.getOrDefault(State.INDEXED, 0), counts.getOrDefault(State.UNCHANGED, 0),
                counts.getOrDefault(State.DELETED, 0), counts.getOrDefault(State.FAILED, 0), false);
    }

    State ingest(String sourceRef) {
        UUID job = journal.start(sourceRef, clock.instant());
        try {
            Optional<CanonicalWork> found = source.fetchMetadata(sourceRef);
            if (found.isEmpty() || !found.get().published()) {
                index.delete(sourceRef);
                journal.advance(job, State.DELETED, null, clock.instant());
                return State.DELETED;
            }
            CanonicalWork work = found.get();
            String text = read(work);
            String hash = hash(work, text);
            journal.advance(job, State.FETCHED, null, clock.instant());

            Optional<IndexWriter.IndexedDocument> existing = index.find(sourceRef).filter(document -> document.contentHash().equals(hash));
            if (existing.isPresent() && existing.get().indexed()) {
                journal.advance(job, State.UNCHANGED, null, clock.instant());
                return State.UNCHANGED;
            }
            UUID documentId;
            if (existing.isPresent()) {
                documentId = existing.get().id();
            } else {
                List<TextChunk> chunks = chunker.split(text);
                if (chunks.isEmpty()) {
                    throw new IllegalStateException("the work has no text");
                }
                documentId = index.begin(new IndexWriter.DocumentRecord(sourceRef, work.title(), work.authors(), work.discipline(),
                        work.license(), work.url(), hash, work.updatedAt()));
                index.addChunks(documentId, chunks);
                journal.advance(job, State.CHUNKED, chunks.size(), clock.instant());
            }
            embed(documentId);
            journal.advance(job, State.EMBEDDED, null, clock.instant());
            index.markIndexed(documentId, clock.instant());
            journal.advance(job, State.INDEXED, null, clock.instant());
            return State.INDEXED;
        } catch (IOException | RuntimeException exception) {
            journal.fail(job, exception.getClass().getSimpleName() + ": " + exception.getMessage(), clock.instant());
            return State.FAILED;
        }
    }

    private State withdraw(String sourceRef) {
        UUID job = journal.start(sourceRef, clock.instant());
        index.delete(sourceRef);
        journal.advance(job, State.DELETED, null, clock.instant());
        return State.DELETED;
    }

    private void embed(UUID documentId) {
        List<IndexWriter.PendingChunk> pending = index.withoutEmbedding(documentId);
        for (int start = 0; start < pending.size(); start += batchSize) {
            List<IndexWriter.PendingChunk> batch = pending.subList(start, Math.min(start + batchSize, pending.size()));
            // The title and section go with the passage: "fraude" in a work titled on mobile money is not any fraud.
            List<float[]> vectors = embeddings.embed(
                    batch.stream().map(chunk -> chunk.title() + "\n" + chunk.locator() + "\n\n" + chunk.content()).toList(),
                    EmbeddingModel.Purpose.DOCUMENT);
            Map<UUID, float[]> byChunk = new LinkedHashMap<>();
            for (int i = 0; i < batch.size(); i++) {
                byChunk.put(batch.get(i).id(), vectors.get(i));
            }
            index.addEmbeddings(embeddings.name(), byChunk);
        }
    }

    private String read(CanonicalWork work) throws IOException {
        WorkFile file = work.files().stream()
                .filter(candidate -> TEXT_TYPES.contains(candidate.mediaType()))
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("no text file (PDF extraction is not available yet)"));
        try (InputStream content = source.fetchContent(work.sourceRef(), file.id())) {
            byte[] bytes = content.readNBytes(MAX_BYTES + 1);
            if (bytes.length > MAX_BYTES) {
                throw new IllegalStateException("the file is larger than " + MAX_BYTES + " bytes");
            }
            return new String(bytes, StandardCharsets.UTF_8);
        }
    }

    /** Over what is indexed and shown: a new title or licence re-indexes, a new modification date alone does not. */
    private static String hash(CanonicalWork work, String text) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            for (String part : List.of(work.title(), String.join(";", work.authors()), String.valueOf(work.license()),
                    String.valueOf(work.url()), text)) {
                digest.update(part.getBytes(StandardCharsets.UTF_8));
                digest.update((byte) 0);
            }
            return HexFormat.of().formatHex(digest.digest());
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException(exception);
        }
    }
}
