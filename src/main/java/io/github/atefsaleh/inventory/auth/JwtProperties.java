package io.github.atefsaleh.inventory.auth;

import java.time.Duration;
import java.util.Base64;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * JWT settings bound from "app.jwt.*" (see application.yml).
 * Validated at startup: the app refuses to start with a missing or weak secret.
 *
 * @param secret     base64-encoded HMAC key, at least 256 bits (from env var JWT_SECRET)
 * @param expiration how long an access token is valid, e.g. 60m
 * @param issuer     value of the "iss" claim, checked when tokens are decoded
 */
@Validated
@ConfigurationProperties("app.jwt")
public record JwtProperties(@NotBlank String secret, @NotNull Duration expiration, @NotBlank String issuer) {

    private static final int MIN_KEY_BYTES = 32; // HS256 needs a key of at least 256 bits

    public SecretKey secretKey() {
        byte[] bytes;
        try {
            bytes = Base64.getDecoder().decode(secret);
        } catch (IllegalArgumentException e) {
            throw new IllegalStateException("app.jwt.secret (JWT_SECRET) must be valid base64", e);
        }
        if (bytes.length < MIN_KEY_BYTES) {
            throw new IllegalStateException("app.jwt.secret (JWT_SECRET) must be at least 256 bits (32 bytes)");
        }
        return new SecretKeySpec(bytes, "HmacSHA256");
    }
}
