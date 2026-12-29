package com.grioteproject.ai.integration.adapter;

import com.grioteproject.ai.integration.CanonicalWork;
import com.grioteproject.ai.integration.ChangesPage;
import com.grioteproject.ai.integration.ScientificSourceConnector;
import com.grioteproject.ai.integration.WorkAccessCache;
import java.io.InputStream;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.springframework.data.redis.core.StringRedisTemplate;

/**
 * Access decisions cached in Valkey for a short time (dossier, section 9: {@code acl:{user}:{work}}),
 * so that a conversation does not ask the platform the same question at every answer. Each work
 * has a generation number in its keys: a work.access_changed webhook bumps it, and every cached
 * decision on that work is stale at once, for every user, in one command. A Valkey failure falls
 * back to asking the platform.
 */
public class CachedAccessConnector implements ScientificSourceConnector, WorkAccessCache {

    private static final String ALLOWED = "1";
    private static final String DENIED = "0";

    private final ScientificSourceConnector source;
    private final StringRedisTemplate valkey;
    private final Duration ttl;

    public CachedAccessConnector(ScientificSourceConnector source, StringRedisTemplate valkey, Duration ttl) {
        this.source = source;
        this.valkey = valkey;
        this.ttl = ttl;
    }

    @Override
    public ChangesPage listChanges(Instant updatedSince, String cursor) {
        return source.listChanges(updatedSince, cursor);
    }

    @Override
    public Optional<CanonicalWork> fetchMetadata(String sourceRef) {
        return source.fetchMetadata(sourceRef);
    }

    @Override
    public InputStream fetchContent(String sourceRef, String fileId) {
        return source.fetchContent(sourceRef, fileId);
    }

    @Override
    public boolean isAccessible(String subject, String sourceRef) {
        return accessible(subject, List.of(sourceRef)).contains(sourceRef);
    }

    @Override
    public Set<String> accessible(String subject, Collection<String> sourceRefs) {
        List<String> works = List.copyOf(new LinkedHashSet<>(sourceRefs));
        List<String> keys;
        List<String> cached;
        try {
            keys = keys(subject, works);
            cached = valkey.opsForValue().multiGet(keys);
        } catch (RuntimeException unavailable) {
            return source.accessible(subject, works);
        }
        Set<String> allowed = new LinkedHashSet<>();
        List<String> unknown = new ArrayList<>();
        for (int i = 0; i < works.size(); i++) {
            String decision = cached == null ? null : cached.get(i);
            if (ALLOWED.equals(decision)) {
                allowed.add(works.get(i));
            } else if (decision == null) {
                unknown.add(works.get(i));
            }
        }
        if (!unknown.isEmpty()) {
            Set<String> fresh = source.accessible(subject, unknown);
            allowed.addAll(fresh);
            remember(keys, works, unknown, fresh);
        }
        return allowed;
    }

    @Override
    public void invalidate(String sourceRef) {
        try {
            valkey.opsForValue().increment(generationKey(sourceRef));
        } catch (RuntimeException unavailable) {
            // Cached decisions expire within the TTL anyway.
        }
    }

    private List<String> keys(String subject, List<String> works) {
        List<String> generations = valkey.opsForValue().multiGet(works.stream().map(CachedAccessConnector::generationKey).toList());
        List<String> keys = new ArrayList<>(works.size());
        for (int i = 0; i < works.size(); i++) {
            String generation = generations == null || generations.get(i) == null ? "0" : generations.get(i);
            keys.add("griote:acl:" + subject + ":" + works.get(i) + ":" + generation);
        }
        return keys;
    }

    private void remember(List<String> keys, List<String> works, List<String> unknown, Set<String> allowed) {
        try {
            for (int i = 0; i < works.size(); i++) {
                if (unknown.contains(works.get(i))) {
                    valkey.opsForValue().set(keys.get(i), allowed.contains(works.get(i)) ? ALLOWED : DENIED, ttl);
                }
            }
        } catch (RuntimeException unavailable) {
            // Not cached: the next answer asks the platform again.
        }
    }

    private static String generationKey(String sourceRef) {
        return "griote:acl-gen:" + sourceRef;
    }
}
