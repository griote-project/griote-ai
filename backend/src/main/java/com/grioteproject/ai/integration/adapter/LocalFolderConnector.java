package com.grioteproject.ai.integration.adapter;

import com.grioteproject.ai.integration.CanonicalWork;
import com.grioteproject.ai.integration.ChangesPage;
import com.grioteproject.ai.integration.ScientificSourceConnector;
import com.grioteproject.ai.integration.WorkChange;
import com.grioteproject.ai.integration.WorkFile;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Works read from a folder of Markdown files, until Griote Platform exposes its v1 API: for
 * development, demonstrations and tests. One file is one work; its header holds the metadata:
 *
 * <pre>
 * ---
 * title: Détection de fraude au mobile money
 * authors: A. Auteur; B. Autrice
 * discipline: Informatique
 * license: CC-BY-4.0
 * status: PUBLISHED
 * url: https://example.org/travail
 * ---
 * Corps du travail en Markdown…
 * </pre>
 *
 * A folder holds no history: {@link #listChanges} lists every work as updated, and the full
 * listing tells the ingestion which works disappeared.
 */
public class LocalFolderConnector implements ScientificSourceConnector {

    static final String PREFIX = "local:";
    static final String BODY = "body";
    private static final Pattern NAME = Pattern.compile("[A-Za-z0-9][A-Za-z0-9._-]{0,120}");
    private static final String FENCE = "---";

    private final Path folder;

    public LocalFolderConnector(Path folder) {
        if (!Files.isDirectory(folder)) {
            throw new IllegalStateException("griote.integration.local.path is not a folder: " + folder.toAbsolutePath());
        }
        this.folder = folder;
    }

    @Override
    public ChangesPage listChanges(Instant updatedSince, String cursor) {
        try (Stream<Path> files = Files.list(folder)) {
            List<WorkChange> changes = files
                    .filter(file -> file.getFileName().toString().endsWith(".md"))
                    .sorted()
                    .map(file -> new WorkChange(PREFIX + stem(file), WorkChange.Kind.UPDATED, modified(file)))
                    .filter(change -> updatedSince == null || change.occurredAt().isAfter(updatedSince))
                    .toList();
            return new ChangesPage(changes, null);
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }

    @Override
    public Optional<CanonicalWork> fetchMetadata(String sourceRef) {
        return file(sourceRef).map(file -> {
            Document document = read(file);
            Map<String, String> meta = document.meta();
            return new CanonicalWork(sourceRef, meta.getOrDefault("title", stem(file)),
                    Arrays.stream(meta.getOrDefault("authors", "").split(";")).map(String::strip).filter(name -> !name.isEmpty()).toList(),
                    meta.get("discipline"), meta.get("license"), meta.getOrDefault("status", CanonicalWork.PUBLISHED),
                    meta.get("url"), List.of(new WorkFile(BODY, "text/markdown")), modified(file));
        });
    }

    @Override
    public InputStream fetchContent(String sourceRef, String fileId) {
        if (!BODY.equals(fileId)) {
            throw new IllegalArgumentException("unknown file " + fileId);
        }
        Path file = file(sourceRef).orElseThrow(() -> new IllegalArgumentException("unknown work " + sourceRef));
        return new ByteArrayInputStream(read(file).body().getBytes(StandardCharsets.UTF_8));
    }

    @Override
    public boolean isAccessible(String subject, String sourceRef) {
        return fetchMetadata(sourceRef).map(CanonicalWork::published).orElse(false);
    }

    /** Only names of this folder: a reference can never point elsewhere on the disk. */
    private Optional<Path> file(String sourceRef) {
        if (sourceRef == null || !sourceRef.startsWith(PREFIX) || !NAME.matcher(sourceRef.substring(PREFIX.length())).matches()) {
            return Optional.empty();
        }
        Path file = folder.resolve(sourceRef.substring(PREFIX.length()) + ".md").normalize();
        return file.getParent().equals(folder.normalize()) && Files.isRegularFile(file) ? Optional.of(file) : Optional.empty();
    }

    private static Document read(Path file) {
        String text;
        try {
            text = Files.readString(file, StandardCharsets.UTF_8).replace("\r\n", "\n");
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
        if (!text.startsWith(FENCE + "\n")) {
            return new Document(Map.of(), text);
        }
        int end = text.indexOf("\n" + FENCE + "\n", FENCE.length());
        if (end < 0) {
            return new Document(Map.of(), text);
        }
        Map<String, String> meta = new LinkedHashMap<>();
        for (String line : text.substring(FENCE.length() + 1, end).split("\n")) {
            int colon = line.indexOf(':');
            if (colon > 0) {
                meta.put(line.substring(0, colon).strip().toLowerCase(java.util.Locale.ROOT), line.substring(colon + 1).strip());
            }
        }
        return new Document(meta, text.substring(end + FENCE.length() + 2));
    }

    private static String stem(Path file) {
        String name = file.getFileName().toString();
        return name.substring(0, name.length() - ".md".length());
    }

    private static Instant modified(Path file) {
        try {
            return Files.getLastModifiedTime(file).toInstant();
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }

    private record Document(Map<String, String> meta, String body) {
    }
}
