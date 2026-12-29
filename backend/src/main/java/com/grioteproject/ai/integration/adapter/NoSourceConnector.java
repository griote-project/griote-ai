package com.grioteproject.ai.integration.adapter;

import com.grioteproject.ai.integration.CanonicalWork;
import com.grioteproject.ai.integration.ChangesPage;
import com.grioteproject.ai.integration.ScientificSourceConnector;
import java.io.InputStream;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

/** No source configured: nothing to index, and nothing may be cited. */
public class NoSourceConnector implements ScientificSourceConnector {

    @Override
    public ChangesPage listChanges(Instant updatedSince, String cursor) {
        return new ChangesPage(List.of(), null);
    }

    @Override
    public Optional<CanonicalWork> fetchMetadata(String sourceRef) {
        return Optional.empty();
    }

    @Override
    public InputStream fetchContent(String sourceRef, String fileId) {
        throw new IllegalArgumentException("no source is configured");
    }

    @Override
    public boolean isAccessible(String subject, String sourceRef) {
        return false;
    }
}
