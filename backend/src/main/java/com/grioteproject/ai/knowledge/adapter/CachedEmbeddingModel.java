package com.grioteproject.ai.knowledge.adapter;

import com.grioteproject.ai.knowledge.port.EmbeddingModel;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;
import org.springframework.data.redis.core.StringRedisTemplate;

/**
 * Query vectors cached in Valkey under the hash of the model and the text (dossier, section 9):
 * the same question asked again costs no model call. Only queries: documents are embedded once
 * and kept in PostgreSQL. A Valkey failure costs the cache, never the answer.
 */
public class CachedEmbeddingModel implements EmbeddingModel {

    private final EmbeddingModel model;
    private final StringRedisTemplate valkey;
    private final Duration ttl;

    public CachedEmbeddingModel(EmbeddingModel model, StringRedisTemplate valkey, Duration ttl) {
        this.model = model;
        this.valkey = valkey;
        this.ttl = ttl;
    }

    @Override
    public List<float[]> embed(List<String> texts, Purpose purpose) {
        if (purpose != Purpose.QUERY || texts.size() != 1) {
            return model.embed(texts, purpose);
        }
        String key = "griote:emb:" + hash(model.name() + "\u0000" + texts.getFirst());
        float[] cached = read(key);
        if (cached != null) {
            return List.of(cached);
        }
        List<float[]> vectors = model.embed(texts, purpose);
        write(key, vectors.getFirst());
        return vectors;
    }

    @Override
    public String name() {
        return model.name();
    }

    @Override
    public boolean configured() {
        return model.configured();
    }

    private float[] read(String key) {
        try {
            String value = valkey.opsForValue().get(key);
            if (value == null) {
                return null;
            }
            ByteBuffer bytes = ByteBuffer.wrap(Base64.getDecoder().decode(value));
            float[] vector = new float[bytes.remaining() / Float.BYTES];
            bytes.asFloatBuffer().get(vector);
            return vector;
        } catch (RuntimeException unavailable) {
            return null;
        }
    }

    private void write(String key, float[] vector) {
        try {
            ByteBuffer bytes = ByteBuffer.allocate(vector.length * Float.BYTES);
            bytes.asFloatBuffer().put(vector);
            valkey.opsForValue().set(key, Base64.getEncoder().encodeToString(bytes.array()), ttl);
        } catch (RuntimeException unavailable) {
            // The answer goes on; the next identical question embeds again.
        }
    }

    private static String hash(String text) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException(exception);
        }
    }
}
