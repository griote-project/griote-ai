package com.grioteproject.ai.integration.adapter;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.grioteproject.ai.integration.CanonicalWork;
import com.grioteproject.ai.integration.ChangesPage;
import com.grioteproject.ai.integration.ScientificSourceConnector;
import com.grioteproject.ai.integration.WorkChange;
import com.grioteproject.ai.integration.WorkFile;
import java.io.InputStream;
import java.time.Instant;
import java.util.Arrays;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;

/**
 * The anti-corruption layer of the dossier (section 7): Griote Platform's v1 API turned into the
 * canonical model, and nothing of the platform's own model beyond this class.
 *
 * <ul>
 *   <li>{@code GET /v1/works?updatedSince=&cursor=}: changes, page by page</li>
 *   <li>{@code GET /v1/works/{id}}: metadata, 404 for a work that no longer exists</li>
 *   <li>{@code GET /v1/works/{id}/files/{fileId}}: the file, streamed, never held whole here</li>
 *   <li>{@code POST /v1/access/check}: which of a set of works a user may read, in one call</li>
 * </ul>
 *
 * Griote AI calls it with a service token and never reads the platform's database. The JSON
 * shapes are those of {@code docs/platform-api.md}, the contract to agree with the platform.
 */
public class GriotePlatformConnector implements ScientificSourceConnector {

    static final String PREFIX = "griote:";
    private static final Pattern ID = Pattern.compile("[A-Za-z0-9_-]{1,64}");

    private final RestClient http;

    /** {@code http} carries the base URL, the service token and the timeouts. */
    public GriotePlatformConnector(RestClient http) {
        this.http = http;
    }

    @Override
    public ChangesPage listChanges(Instant updatedSince, String cursor) {
        ChangesResponse page = http.get()
                .uri(builder -> {
                    builder.path("/v1/works");
                    if (updatedSince != null) {
                        builder.queryParam("updatedSince", updatedSince.toString());
                    }
                    if (cursor != null) {
                        builder.queryParam("cursor", cursor);
                    }
                    return builder.build();
                })
                .retrieve()
                .body(ChangesResponse.class);
        if (page == null) {
            return new ChangesPage(List.of(), null);
        }
        List<WorkChange> changes = page.items().stream()
                .filter(item -> item.id() != null && ID.matcher(item.id()).matches() && kind(item.change()).isPresent())
                .map(item -> new WorkChange(PREFIX + item.id(), kind(item.change()).orElseThrow(), item.occurredAt()))
                .toList();
        return new ChangesPage(changes, page.nextCursor());
    }

    @Override
    public Optional<CanonicalWork> fetchMetadata(String sourceRef) {
        Optional<String> id = id(sourceRef);
        if (id.isEmpty()) {
            return Optional.empty();
        }
        try {
            WorkResponse work = http.get().uri("/v1/works/{id}", id.get()).retrieve().body(WorkResponse.class);
            return Optional.ofNullable(work).map(found -> new CanonicalWork(sourceRef, found.title(),
                    found.authors() == null ? List.of() : found.authors(), found.discipline(), found.license(), found.status(),
                    found.url(), found.files() == null ? List.of() : found.files().stream().map(file -> new WorkFile(file.id(), file.mediaType())).toList(),
                    found.updatedAt()));
        } catch (HttpClientErrorException.NotFound | HttpClientErrorException.Gone missing) {
            return Optional.empty();
        }
    }

    @Override
    public InputStream fetchContent(String sourceRef, String fileId) {
        String id = id(sourceRef).orElseThrow(() -> new IllegalArgumentException("not a Griote Platform work: " + sourceRef));
        if (!ID.matcher(fileId).matches()) {
            throw new IllegalArgumentException("invalid file id");
        }
        // Not closed here: the caller reads the file as it arrives and closes the stream.
        return http.get().uri("/v1/works/{id}/files/{fileId}", id, fileId)
                .accept(MediaType.APPLICATION_OCTET_STREAM, MediaType.ALL)
                .exchange((request, response) -> {
                    if (!response.getStatusCode().is2xxSuccessful()) {
                        response.close();
                        throw new IllegalStateException("the platform answered HTTP " + response.getStatusCode().value() + " for a file");
                    }
                    return response.getBody();
                }, false);
    }

    @Override
    public boolean isAccessible(String subject, String sourceRef) {
        return accessible(subject, List.of(sourceRef)).contains(sourceRef);
    }

    @Override
    public Set<String> accessible(String subject, Collection<String> sourceRefs) {
        List<String> ids = sourceRefs.stream().map(GriotePlatformConnector::id).flatMap(Optional::stream).distinct().toList();
        if (ids.isEmpty()) {
            return Set.of();
        }
        AccessResponse response = http.post().uri("/v1/access/check")
                .contentType(MediaType.APPLICATION_JSON)
                .body(new AccessRequest(subject, ids))
                .retrieve()
                .onStatus(status -> status == HttpStatus.NOT_FOUND, (request, reply) -> {
                    throw new IllegalStateException("the platform has no access check");
                })
                .body(AccessResponse.class);
        Set<String> allowed = new LinkedHashSet<>();
        if (response != null && response.allowed() != null) {
            response.allowed().stream().filter(ids::contains).forEach(id -> allowed.add(PREFIX + id));
        }
        return allowed;
    }

    /** A kind added by a later platform version is skipped, not a reason to lose the page. */
    static Optional<WorkChange.Kind> kind(String change) {
        return Arrays.stream(WorkChange.Kind.values()).filter(kind -> kind.name().equals(change)).findFirst();
    }

    /** Only references of this source, with an id the platform could have issued. */
    static Optional<String> id(String sourceRef) {
        if (sourceRef == null || !sourceRef.startsWith(PREFIX)) {
            return Optional.empty();
        }
        String id = sourceRef.substring(PREFIX.length());
        return ID.matcher(id).matches() ? Optional.of(id) : Optional.empty();
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record ChangesResponse(List<ChangeItem> items, String nextCursor) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record ChangeItem(String id, String change, Instant occurredAt) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record WorkResponse(String id, String title, List<String> authors, String discipline, String license, String status,
                        String url, List<FileItem> files, Instant updatedAt) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record FileItem(String id, String mediaType) {
    }

    record AccessRequest(String subject, List<String> workIds) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record AccessResponse(List<String> allowed) {
    }
}
