package com.grioteproject.ai.identity.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * How access tokens are verified. Whether Griote AI reuses the identity of Griote Platform is
 * still open (dossier, section 15), so both are supported: an OIDC provider through its JWK set,
 * or the HMAC secret Griote Platform signs its own tokens with.
 */
@ConfigurationProperties("griote.identity")
public record IdentityProperties(String jwkSetUri, String hmacSecret, String issuer, String audience) {

    static final int MIN_SECRET_BYTES = 32;

    boolean hasJwkSetUri() {
        return jwkSetUri != null && !jwkSetUri.isBlank();
    }

    boolean hasHmacSecret() {
        return hmacSecret != null && !hmacSecret.isBlank();
    }

    boolean hasIssuer() {
        return issuer != null && !issuer.isBlank();
    }

    boolean hasAudience() {
        return audience != null && !audience.isBlank();
    }
}
