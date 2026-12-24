package io.github.atefsaleh.inventory.auth.dto;

/**
 * @param expiresIn token lifetime in seconds
 */
public record TokenResponse(String accessToken, String tokenType, long expiresIn) {

    public static TokenResponse bearer(String accessToken, long expiresIn) {
        return new TokenResponse(accessToken, "Bearer", expiresIn);
    }
}
