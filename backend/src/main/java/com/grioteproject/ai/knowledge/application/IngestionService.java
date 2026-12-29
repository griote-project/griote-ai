package com.grioteproject.ai.knowledge.application;

import com.grioteproject.ai.integration.CanonicalWork;
import com.grioteproject.ai.integration.ChangesPage;
import com.grioteproject.ai.integration.ScientificSourceConnector;
import com.grioteproject.ai.integration.WorkChange;
import com.grioteproject.ai.integration.WorkFile;
import com.grioteproject.ai.knowledge.CorpusSynchronizer;
import com.grioteproject.ai.knowledge.SyncReport;
import com.grioteproject.ai.knowledge.domain.Chunker;
import com.grioteproject.ai.knowledge.domain.ExtractedText;
import com.grioteproject.ai.knowledge.domain.TextChunk;
import com.grioteproject.ai.knowledge.port.DocumentArchive;
import com.grioteproject.ai.knowledge.port.EmbeddingModel;
import com.grioteproject.ai.knowledge.port.IndexWriter;
import com.grioteproject.ai.knowledge.port.IngestionJournal;
import com.grioteproject.ai.knowledge.port.IngestionJournal.State;
import com.grioteproject.ai.knowledge.port.TextExtractor;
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
 * The ingestion of the dossier (section 9): fetch, archive, extract, chunk, embed, index, one
 * work at a time, each step written to the journal. A work whose content did not change is left
 * alone; a work whose chunks are stored but not all embedded resumes at the embedding. A work
 * that fails does not stop the others.
 */
public class IngestionService implements CorpusSynchronizer {

    private final ScientificSourceConnector source;
    private final IndexWriter index;
    private final IngestionJournal journal;
    private final EmbeddingModel embeddings;
    private final TextExtractor extractor;
    private final DocumentArchive archive;
    private final Chunker chunker;
    private final int batchSize;
    private final int maxFileBytes;
    private final Clock clock;

    public IngestionService(ScientificSourceConnector source, IndexWriter index, IngestionJournal journal,
                            EmbeddingModel embeddings, TextExtractor extractor, DocumentArchive archive,
                            Chunker chunker, int batchSize, int maxFileBytes, Clock clock) {
        this.source = source;
        this.index = index;
        this.journal = journal;
        this.embeddings = embeddings;
        this.extractor = extractor;
        this.archive = archive;
        this.chunker = chunker;
        this.batchSize = batchSize;
        this.maxFileBytes = maxFileBytes;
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
                State outcome = apply(change);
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

    /** One change of the source. A failure is in the journal; it is not rethrown, the next change goes on. */
    public State apply(WorkChange change) {
        return change.kind() == WorkChange.Kind.DELETED ? withdraw(change.sourceRef()) : ingest(change.sourceRef());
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
            WorkFile file = indexable(work);
            byte[] content = download(work, file);
            String hash = hash(work, content);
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
                ExtractedText text = extractor.extract(file.mediaType(), content);
                List<TextChunk> chunks = text.isBlank() ? List.of() : chunker.split(text);
                if (chunks.isEmpty()) {
                    throw new IllegalStateException("the file has no text layer");
                }
                String fileKey = archive.keep(sourceRef, hash, file.mediaType(), content);
                documentId = index.begin(new IndexWriter.DocumentRecord(sourceRef, work.title(), work.authors(), work.discipline(),
                        work.license(), work.url(), hash, work.updatedAt(), file.mediaType(), fileKey));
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

    /** The first file of the work in a format an extractor reads, in the order the source lists them. */
    private WorkFile indexable(CanonicalWork work) {
        return work.files().stream()
                .filter(candidate -> extractor.supports(candidate.mediaType()))
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("no file in a readable format"));
    }

    private byte[] download(CanonicalWork work, WorkFile file) throws IOException {
        try (InputStream content = source.fetchContent(work.sourceRef(), file.id())) {
            byte[] bytes = content.readNBytes(maxFileBytes + 1);
            if (bytes.length > maxFileBytes) {
                throw new IllegalStateException("the file is larger than " + maxFileBytes + " bytes");
            }
            return bytes;
        }
    }

    /** Over what is indexed and shown: a new title or licence re-indexes, a new modification date alone does not. */
    private static String hash(CanonicalWork work, byte[] content) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            for (String part : List.of(work.title(), String.join(";", work.authors()), String.valueOf(work.license()),
                    String.valueOf(work.url()))) {
                digest.update(part.getBytes(StandardCharsets.UTF_8));
                digest.update((byte) 0);
            }
            digest.update(content);
            return HexFormat.of().formatHex(digest.digest());
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException(exception);
        }
    }
}
