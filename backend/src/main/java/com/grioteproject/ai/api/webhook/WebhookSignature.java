package com.grioteproject.ai.api.webhook;

import java.nio.charset.StandardCharsets;
import java.security.InvalidKeyException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/**
 * {@code X-Griote-Signature: sha256=<hex>} over {@code <timestamp>.<body>}, the timestamp being
 * {@code X-Griote-Timestamp} in epoch seconds: the scheme of Stripe and GitHub webhooks. The
 * timestamp bounds replay; the comparison takes constant time.
 */
final class WebhookSignature {

    static final String PREFIX = "sha256=";

    private final byte[] secret;
    private final Duration tolerance;

    WebhookSignature(String secret, Duration tolerance) {
        this.secret = secret == null ? new byte[0] : secret.getBytes(StandardCharsets.UTF_8);
        this.tolerance = tolerance;
    }

    /** Below 32 bytes a secret can be guessed: such a configuration accepts no webhook. */
    boolean configured() {
        return secret.length >= 32;
    }

    boolean verify(String timestamp, String signature, byte[] body, Instant now) {
        if (!configured() || timestamp == null || signature == null || !signature.startsWith(PREFIX)) {
            return false;
        }
        long seconds;
        try {
            seconds = Long.parseLong(timestamp);
        } catch (NumberFormatException exception) {
            return false;
        }
        if (Duration.between(Instant.ofEpochSecond(seconds), now).abs().compareTo(tolerance) > 0) {
            return false;
        }
        byte[] expected;
        byte[] given;
        try {
            expected = sign(timestamp, body);
            given = HexFormat.of().parseHex(signature.substring(PREFIX.length()));
        } catch (IllegalArgumentException exception) {
            return false;
        }
        return MessageDigest.isEqual(expected, given);
    }

    byte[] sign(String timestamp, byte[] body) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret, "HmacSHA256"));
            mac.update((timestamp + ".").getBytes(StandardCharsets.UTF_8));
            return mac.doFinal(body);
        } catch (NoSuchAlgorithmException | InvalidKeyException exception) {
            throw new IllegalStateException(exception);
        }
    }
}
